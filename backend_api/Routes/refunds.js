import express from "express";
import mongoose from "mongoose";
import { Order } from "../Models/order.js";
import { REFUND_OPEN, REFUND_REASONS, Refund } from "../Models/refund.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { publish } from "../utils/live.js";
import { money, notify, notifyAdmins } from "../utils/notify.js";
import { REASON_LABELS, REFUND_WINDOW_DAYS, addHistory, escalateOverdue, executeRefund, lineRemaining } from "../utils/refunds.js";

export const refundsRouter = express.Router();
const vendorOnly = [requireAuth, requireRole("vendor", "admin")];
const DAY = 24 * 3600 * 1000;

const text = (v, max) => (typeof v === "string" ? v.trim().slice(0, max) : "");

/** Quantité d'une ligne déjà couverte par une demande en cours (évite de demander deux fois la même chose). */
async function openQuantities(orderId) {
    const open = await Refund.find({ orderId, status: { $in: ["requested", "rejected_by_vendor", "escalated"] } }).lean();
    const map = new Map();
    open.forEach((r) => r.items.forEach((i) => map.set(String(i.itemId), (map.get(String(i.itemId)) ?? 0) + i.quantity)));
    return map;
}

// =====================================================================
// ACHETEUR
// =====================================================================

/**
 * Ce que l'acheteur peut encore faire rembourser sur une commande (pour l'écran de demande).
 * Indique aussi le délai restant et les demandes déjà faites.
 */
refundsRouter.get("/api/orders/:id/refund-options", requireAuth, validateObjectId, async (req, res) => {
    try {
        const order = await Order.findOne({ _id: req.params.id, buyerId: req.user._id }).lean();
        if (!order) return notFound(res, "Commande introuvable.");
        const pending = await openQuantities(order._id);
        const deadline = new Date(new Date(order.paidAt ?? order.createdAt).getTime() + REFUND_WINDOW_DAYS * DAY);
        // Valeurs normalisées : les anciennes commandes peuvent avoir des champs manquants ou des prix décimaux.
        const items = order.items.map((i) => ({
            itemId: String(i._id), productId: i.productId ? String(i.productId) : "", productName: i.productName ?? "", image: i.image ?? "",
            unitPrice: Math.round(Number(i.unitPrice) || 0), quantity: Number(i.quantity) || 0, fulfillment: i.fulfillment ?? "processing",
            refundableQuantity: Math.max(0, i.quantity - (i.refundedQuantity ?? 0) - (pending.get(String(i._id)) ?? 0)),
        }));
        const requests = await Refund.find({ orderId: order._id }).sort({ createdAt: -1 }).lean();
        return res.json({
            orderId: String(order._id), receiptNumber: order.receiptNumber ?? "", status: order.status,
            deadline: deadline.toISOString(), open: order.status === "paid" && Date.now() <= deadline.getTime(),
            reasons: REFUND_REASONS.filter((r) => r !== "cancel_before_shipping").map((value) => ({ value, label: REASON_LABELS[value] })),
            items, requests,
        });
    } catch (e) {
        return serverError(res, e);
    }
});

/**
 * Demander un remboursement. Corps : { orderId, items: [{ itemId, quantity }], reason, details }.
 * - Les articles de plusieurs vendeurs → une demande par vendeur.
 * - Articles PAS ENCORE EXPÉDIÉS → annulation remboursée immédiatement et remise en stock.
 * - Sinon → le vendeur a VENDOR_RESPONSE_DAYS jours pour répondre.
 */
refundsRouter.post("/api/refunds", requireAuth, async (req, res) => {
    try {
        const { orderId, items } = req.body;
        const reason = REFUND_REASONS.includes(req.body.reason) ? req.body.reason : null;
        const details = text(req.body.details, 1000);
        if (!mongoose.isValidObjectId(orderId)) return res.status(400).json({ msg: "Commande invalide." });
        if (!reason) return res.status(400).json({ msg: "Choisissez un motif." });
        if (!Array.isArray(items) || items.length === 0) return res.status(400).json({ msg: "Choisissez au moins un article." });
        if (["other", "not_as_described", "damaged", "wrong_item"].includes(reason) && details.length < 10) {
            return res.status(400).json({ msg: "Décrivez le problème (10 caractères minimum)." });
        }

        const order = await Order.findOne({ _id: orderId, buyerId: req.user._id });
        if (!order) return notFound(res, "Commande introuvable.");
        if (order.status !== "paid") return res.status(400).json({ msg: "Seule une commande payée peut être remboursée." });
        const deadline = new Date(order.paidAt ?? order.createdAt).getTime() + REFUND_WINDOW_DAYS * DAY;
        if (Date.now() > deadline) return res.status(400).json({ msg: `Le délai de ${REFUND_WINDOW_DAYS} jours pour demander un remboursement est dépassé.` });

        const pending = await openQuantities(order._id);
        const byVendor = new Map();
        for (const wanted of items) {
            const line = mongoose.isValidObjectId(wanted?.itemId) ? order.items.id(wanted.itemId) : null;
            const qty = Number.parseInt(wanted?.quantity, 10);
            if (!line || !Number.isInteger(qty) || qty < 1) return res.status(400).json({ msg: "Article invalide." });
            const available = line.quantity - (line.refundedQuantity ?? 0) - (pending.get(String(line._id)) ?? 0);
            if (qty > available) return res.status(400).json({ msg: `« ${line.productName} » : ${available} article(s) remboursable(s) au maximum.` });
            const key = String(line.vendorId);
            if (!byVendor.has(key)) byVendor.set(key, []);
            byVendor.get(key).push({ line, qty });
        }

        const created = [];
        for (const [vendorId, lines] of byVendor) {
            const notShipped = lines.every(({ line }) => (line.fulfillment ?? "processing") === "processing");
            const amount = lines.reduce((s, { line, qty }) => s + Math.min(line.unitPrice * qty, lineRemaining(line)), 0);
            const refund = new Refund({
                orderId: order._id, buyerId: req.user._id, vendorId, receiptNumber: order.receiptNumber,
                items: lines.map(({ line, qty }) => ({ itemId: line._id, productId: line.productId, productName: line.productName, image: line.image, unitPrice: line.unitPrice, quantity: qty })),
                requestedAmount: amount,
                reason: notShipped ? "cancel_before_shipping" : reason,
                details,
                history: [],
            });
            addHistory(refund, "requested", "buyer", `${REASON_LABELS[reason]}${details ? ` — ${details}` : ""}`);
            await refund.save();
            publish("refund_requested", { refundId: String(refund._id), receiptNumber: order.receiptNumber, amount, buyerId: String(req.user._id) });

            if (notShipped) {
                // Rien n'est parti : annulation immédiate, stock rétabli.
                await executeRefund(refund._id, { amount, restock: true, by: "system", note: "Annulation avant expédition : remboursement automatique." });
            } else {
                await notify(vendorId, {
                    type: "refund", title: "Demande de remboursement",
                    body: `#${order.receiptNumber} — ${money(amount)} · ${REASON_LABELS[reason]}. Répondez sous ${process.env.REFUND_VENDOR_RESPONSE_DAYS ?? 3} jours.`,
                    data: { refundId: String(refund._id) },
                });
                await notify(req.user._id, {
                    type: "refund", title: "Demande envoyée",
                    body: `Le vendeur a ${process.env.REFUND_VENDOR_RESPONSE_DAYS ?? 3} jours pour répondre. Sans réponse, StoreApp tranchera.`,
                    data: { refundId: String(refund._id) },
                });
            }
            created.push(await Refund.findById(refund._id).lean());
        }
        return res.status(201).json(created);
    } catch (e) {
        if (e.message?.includes("Stripe")) return res.status(502).json({ msg: e.message });
        return handleError(res, e);
    }
});

// Mes demandes (acheteur).
refundsRouter.get("/api/refunds", requireAuth, async (req, res) => {
    try {
        await escalateOverdue();
        return res.json(await Refund.find({ buyerId: req.user._id }).sort({ createdAt: -1 }).limit(100).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

// L'acheteur conteste le refus du vendeur → l'admin tranche.
refundsRouter.post("/api/refunds/:id/escalate", requireAuth, validateObjectId, async (req, res) => {
    try {
        const refund = await Refund.findOne({ _id: req.params.id, buyerId: req.user._id });
        if (!refund) return notFound(res, "Demande introuvable.");
        if (refund.status !== "rejected_by_vendor") return res.status(400).json({ msg: "Seule une demande refusée par le vendeur peut être contestée." });
        addHistory(refund, "escalated", "buyer", text(req.body.note, 1000) || "Le client conteste le refus du vendeur.");
        await refund.save();
        await notifyAdmins({ type: "refund", title: "Litige à trancher", body: `#${refund.receiptNumber} — le client conteste`, data: { refundId: String(refund._id) } });
        await notify(refund.vendorId, { type: "refund", title: "Litige ouvert", body: `#${refund.receiptNumber} : le client conteste votre refus. StoreApp va trancher.`, data: { refundId: String(refund._id) } });
        publish("refund_escalated", { refundId: String(refund._id), receiptNumber: refund.receiptNumber });
        return res.json(refund);
    } catch (e) {
        return serverError(res, e);
    }
});

// L'acheteur retire sa demande.
refundsRouter.post("/api/refunds/:id/cancel", requireAuth, validateObjectId, async (req, res) => {
    try {
        const refund = await Refund.findOne({ _id: req.params.id, buyerId: req.user._id });
        if (!refund) return notFound(res, "Demande introuvable.");
        if (!["requested", "rejected_by_vendor", "escalated"].includes(refund.status)) return res.status(400).json({ msg: "Cette demande ne peut plus être annulée." });
        addHistory(refund, "cancelled", "buyer", "Demande retirée par le client.");
        await refund.save();
        await notify(refund.vendorId, { type: "refund", title: "Demande retirée", body: `#${refund.receiptNumber} : le client a retiré sa demande.`, data: { refundId: String(refund._id) } });
        return res.json(refund);
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// VENDEUR
// =====================================================================
refundsRouter.get("/api/vendor/refunds", vendorOnly, async (req, res) => {
    try {
        await escalateOverdue();
        return res.json(await Refund.find({ vendorId: req.user._id }).sort({ createdAt: -1 }).limit(100).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

/** Le vendeur accepte (remboursement total ou partiel, remise en stock possible) ou refuse (motif obligatoire). */
refundsRouter.post("/api/vendor/refunds/:id", vendorOnly, validateObjectId, async (req, res) => {
    try {
        const refund = await Refund.findOne({ _id: req.params.id, vendorId: req.user._id });
        if (!refund) return notFound(res, "Demande introuvable.");
        if (refund.status !== "requested") return res.status(400).json({ msg: "Cette demande n'attend plus votre réponse." });
        const note = text(req.body.note, 1000);

        if (req.body.action === "approve") {
            const amount = req.body.amount != null ? Math.round(Number(req.body.amount) * 100) : refund.requestedAmount;
            if (!Number.isFinite(amount) || amount <= 0 || amount > refund.requestedAmount) return res.status(400).json({ msg: "Montant invalide." });
            const done = await executeRefund(refund._id, { amount, restock: Boolean(req.body.restock), by: "vendor", note });
            return res.json(done);
        }
        if (req.body.action === "reject") {
            if (note.length < 5) return res.status(400).json({ msg: "Expliquez votre refus au client." });
            addHistory(refund, "rejected_by_vendor", "vendor", note);
            refund.decidedBy = "vendor";
            refund.decisionNote = note;
            await refund.save();
            await notify(refund.buyerId, {
                type: "refund", title: "Demande refusée par le vendeur",
                body: `#${refund.receiptNumber} : ${note}. Vous pouvez contester : StoreApp tranchera.`,
                data: { refundId: String(refund._id) },
            });
            return res.json(refund);
        }
        return res.status(400).json({ msg: "Action inconnue." });
    } catch (e) {
        if (e.message?.includes("Stripe") || e.message?.includes("rembourser")) return res.status(400).json({ msg: e.message });
        return handleError(res, e);
    }
});

export { REFUND_OPEN };
