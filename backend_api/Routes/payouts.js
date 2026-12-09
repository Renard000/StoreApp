import express from "express";
import { Order } from "../Models/order.js";
import { User } from "../Models/User.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { serverError } from "../utils/http.js";
import { FEE_PERCENT, payAllDueForVendor, splitAmount } from "../utils/payouts.js";
import { stripe } from "../utils/stripe.js";

export const payoutsRouter = express.Router();
const vendorOnly = [requireAuth, requireRole("vendor", "admin")];

/** Adresse publique du serveur, pour les liens de retour de Stripe. */
const publicBase = (req) => process.env.PUBLIC_URL || `${req.protocol}://${req.get("host")}`;

// ---------- 1. Inscription Stripe du vendeur (Connect Express) ----------
// Renvoie un lien vers la page Stripe sécurisée où le vendeur saisit identité et compte bancaire.
payoutsRouter.post("/api/vendor/stripe/onboard", vendorOnly, async (req, res) => {
    try {
        const user = await User.findById(req.user._id);
        if (!user.stripeAccountId) {
            const account = await stripe.accounts.create({
                type: "express",
                country: process.env.STRIPE_CONNECT_COUNTRY || "CA",
                email: user.email,
                capabilities: { transfers: { requested: true } },
                business_profile: { name: user.storeName || user.fullName },
                metadata: { userId: String(user._id) },
            });
            user.stripeAccountId = account.id;
            await user.save();
        }
        const link = await stripe.accountLinks.create({
            account: user.stripeAccountId,
            refresh_url: `${publicBase(req)}/api/stripe/connect/refresh`,
            return_url: `${publicBase(req)}/api/stripe/connect/return`,
            type: "account_onboarding",
        });
        return res.json({ url: link.url });
    } catch (e) {
        return serverError(res, e);
    }
});

// Pages de retour (ouvertes dans le navigateur du téléphone) : invitent à revenir dans l'app.
const backToApp = (title, text) => `<!doctype html><html lang="fr"><meta name="viewport" content="width=device-width,initial-scale=1">
<body style="font-family:system-ui;background:#1A1733;color:#fff;display:grid;place-items:center;height:100vh;margin:0;text-align:center">
<div><div style="font-size:56px">💳</div><h1>${title}</h1><p style="color:#D9D6F2">${text}</p></div></body></html>`;
payoutsRouter.get("/api/stripe/connect/return", (_req, res) =>
    res.send(backToApp("C'est fait !", "Revenez dans StoreApp : votre statut de paiement se met à jour.")));
payoutsRouter.get("/api/stripe/connect/refresh", (_req, res) =>
    res.send(backToApp("Lien expiré", "Revenez dans StoreApp et touchez à nouveau « Recevoir mes paiements ».")));

// ---------- 2. Statut du compte (relu chez Stripe à chaque appel) ----------
payoutsRouter.get("/api/vendor/stripe/status", vendorOnly, async (req, res) => {
    try {
        const user = await User.findById(req.user._id);
        if (!user.stripeAccountId) return res.json({ connected: false, payoutsEnabled: false, detailsSubmitted: false, feePercent: FEE_PERCENT });

        const account = await stripe.accounts.retrieve(user.stripeAccountId);
        const enabled = Boolean(account.payouts_enabled && account.capabilities?.transfers === "active");
        if (enabled !== user.payoutsEnabled) {
            user.payoutsEnabled = enabled;
            await user.save();
            // Inscription terminée : on verse ce qui attendait (commandes déjà livrées).
            if (enabled) payAllDueForVendor(user._id).catch((e) => console.error(e));
        }
        return res.json({ connected: true, payoutsEnabled: enabled, detailsSubmitted: Boolean(account.details_submitted), feePercent: FEE_PERCENT });
    } catch (e) {
        return serverError(res, e);
    }
});

// Lien vers le tableau de bord Stripe Express du vendeur (ses virements, son compte bancaire).
payoutsRouter.post("/api/vendor/stripe/dashboard", vendorOnly, async (req, res) => {
    try {
        const user = await User.findById(req.user._id).lean();
        if (!user.stripeAccountId) return res.status(400).json({ msg: "Compte de paiement non configuré." });
        const link = await stripe.accounts.createLoginLink(user.stripeAccountId);
        return res.json({ url: link.url });
    } catch (e) {
        return serverError(res, e);
    }
});

// ---------- 3. Mes gains ----------
// En attente = payé par le client mais pas encore livré ; à verser = livré, virement en cours ; versé = transféré.
payoutsRouter.get("/api/vendor/earnings", vendorOnly, async (req, res) => {
    try {
        const me = String(req.user._id);
        const orders = await Order.find({ status: "paid", "items.vendorId": req.user._id }).sort({ paidAt: -1 }).limit(200).lean();
        const totals = { pending: 0, due: 0, paid: 0, fees: 0 };
        const history = [];
        for (const o of orders) {
            const mine = o.items.filter((i) => String(i.vendorId) === me);
            const gross = mine.reduce((s, i) => s + i.unitPrice * i.quantity - (i.refundedAmount ?? 0), 0);
            if (gross <= 0 && !mine.some((i) => i.transferId)) continue; // entièrement remboursée avant versement
            const transferred = mine.filter((i) => i.transferId);
            // Lignes encore « dues » (non remboursées en totalité).
            const open = mine.filter((i) => i.unitPrice * i.quantity - (i.refundedAmount ?? 0) > 0);
            const delivered = open.every((i) => i.fulfillment === "delivered");
            let state;
            if (open.every((i) => i.transferId)) {
                state = "paid";
                totals.paid += transferred.reduce((s, i) => s + i.vendorAmount, 0);
                totals.fees += transferred.reduce((s, i) => s + i.platformFee, 0);
            } else if (delivered) {
                state = "due";
                totals.due += splitAmount(gross).net;
            } else {
                state = "pending";
                totals.pending += splitAmount(gross).net;
            }
            history.push({
                orderId: o._id,
                receiptNumber: o.receiptNumber,
                date: transferred[0]?.transferredAt ?? o.paidAt ?? o.createdAt,
                gross,
                net: state === "paid" ? transferred.reduce((s, i) => s + i.vendorAmount, 0) : splitAmount(gross).net,
                state,
            });
        }
        // Des commandes livrées attendent encore leur virement (ex. échec réseau) : on retente en arrière-plan.
        if (totals.due > 0 && req.user.payoutsEnabled) payAllDueForVendor(req.user._id).catch((e) => console.error(e));
        return res.json({ feePercent: FEE_PERCENT, ...totals, history });
    } catch (e) {
        return serverError(res, e);
    }
});
