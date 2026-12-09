import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { Refund } from "../Models/refund.js";
import { publish } from "./live.js";
import { money, notify, notifyAdmins } from "./notify.js";
import { FEE_PERCENT } from "./payouts.js";
import { stripe } from "./stripe.js";

export const REFUND_WINDOW_DAYS = Number(process.env.REFUND_WINDOW_DAYS ?? 30);
export const VENDOR_RESPONSE_DAYS = Number(process.env.REFUND_VENDOR_RESPONSE_DAYS ?? 3);

export const REASON_LABELS = {
    not_received: "Colis non reçu",
    damaged: "Article endommagé",
    wrong_item: "Mauvais article reçu",
    not_as_described: "Non conforme à la description",
    changed_mind: "Changement d'avis",
    cancel_before_shipping: "Annulation avant expédition",
    other: "Autre raison",
};

export function addHistory(refund, status, by, note = "") {
    refund.status = status;
    refund.history.push({ status, by, note, at: new Date() });
}

/** Montant déjà remboursable sur une ligne (en cents). */
export const lineRemaining = (item) => item.unitPrice * item.quantity - (item.refundedAmount ?? 0);

/**
 * EXÉCUTE un remboursement Stripe et met tout à jour.
 * - amount : cents (≤ montant demandé, ≤ reste de la commande) ;
 * - si le vendeur a DÉJÀ été payé pour ces articles → on reprend sa part (annulation partielle du transfert) ;
 * - sinon → les montants remboursés sont déduits de son futur versement ;
 * - restock : remet les articles en stock (non expédiés, ou retournés).
 * Idempotent : la clé Stripe empêche un double remboursement si l'appel est rejoué.
 */
export async function executeRefund(refundId, { amount, restock, by, note = "" }) {
    const refund = await Refund.findById(refundId);
    if (!refund) throw new Error("Demande introuvable.");
    if (refund.status === "refunded") return refund;
    const order = await Order.findById(refund.orderId);
    if (!order?.paymentIntentId) throw new Error("Commande sans paiement.");

    const lines = refund.items.map((ri) => order.items.id(ri.itemId)).filter(Boolean);
    const maxForLines = lines.reduce((s, l) => s + lineRemaining(l), 0);
    const orderRemaining = order.total - (order.refundedTotal ?? 0);
    const value = Math.min(Math.round(amount ?? refund.requestedAmount), maxForLines, orderRemaining);
    if (value <= 0) throw new Error("Rien à rembourser : ces articles ont déjà été remboursés.");

    try {
        // 1) Rembourser le client.
        const stripeRefund = await stripe.refunds.create(
            { payment_intent: order.paymentIntentId, amount: value, metadata: { refundId: String(refund._id), orderId: String(order._id) } },
            { idempotencyKey: `refund-${refund._id}-${value}` },
        );
        refund.stripeRefundId = stripeRefund.id;

        // 2) Répartir le montant sur les lignes (au prorata), et reprendre la part déjà versée au vendeur.
        let left = value;
        const reversals = new Map(); // transferId → cents à reprendre
        lines.forEach((line, index) => {
            const remaining = lineRemaining(line);
            const share = index === lines.length - 1 ? left : Math.min(remaining, Math.round((value * remaining) / maxForLines));
            left -= share;
            line.refundedAmount = (line.refundedAmount ?? 0) + share;
            const requested = refund.items.find((ri) => String(ri.itemId) === String(line._id));
            if (requested && share >= requested.unitPrice * requested.quantity) {
                line.refundedQuantity = Math.min(line.quantity, (line.refundedQuantity ?? 0) + requested.quantity);
            }
            if (line.transferId) {
                const vendorShare = Math.round((share * (100 - FEE_PERCENT)) / 100);
                reversals.set(line.transferId, (reversals.get(line.transferId) ?? 0) + Math.min(vendorShare, line.vendorAmount ?? vendorShare));
            }
        });
        for (const [transferId, cents] of reversals) {
            if (cents <= 0) continue;
            const reversal = await stripe.transfers.createReversal(
                transferId,
                { amount: cents, metadata: { refundId: String(refund._id) } },
                { idempotencyKey: `reversal-${refund._id}-${transferId}` },
            );
            refund.transferReversalId = reversal.id;
            lines.filter((l) => l.transferId === transferId).forEach((l) => { l.vendorAmount = Math.max(0, (l.vendorAmount ?? 0) - cents); });
        }

        order.refundedTotal = (order.refundedTotal ?? 0) + value;
        order.refundStatus = order.refundedTotal >= order.total ? "full" : "partial";
        await order.save();

        // 3) Remise en stock.
        if (restock) {
            await Promise.all(refund.items.map((ri) => Product.updateOne({ _id: ri.productId }, { $inc: { quantity: ri.quantity } })));
        }

        refund.refundedAmount = value;
        refund.restock = Boolean(restock);
        refund.decidedBy = by;
        refund.decisionNote = note;
        addHistory(refund, "refunded", by, note || `Remboursé : ${money(value)}`);
        await refund.save();

        const partial = value < refund.requestedAmount;
        await notify(refund.buyerId, {
            type: "refund",
            title: partial ? "Remboursement partiel effectué" : "Remboursement effectué ✅",
            body: `${money(value)} pour la commande #${refund.receiptNumber}. Comptez 5 à 10 jours ouvrables selon votre banque.${note ? ` Note : ${note}` : ""}`,
            data: { refundId: String(refund._id), orderId: String(order._id) },
        });
        await notify(refund.vendorId, {
            type: "refund",
            title: "Remboursement effectué",
            body: `#${refund.receiptNumber} — ${money(value)} remboursé au client${reversals.size ? " (repris sur votre versement)" : " (déduit de votre prochain versement)"}.`,
            data: { refundId: String(refund._id), orderId: String(order._id) },
        });
        publish("refund_completed", { refundId: String(refund._id), amount: value, receiptNumber: refund.receiptNumber });
        return refund;
    } catch (e) {
        if (e?.type?.startsWith?.("Stripe")) {
            addHistory(refund, "failed", "system", `Stripe : ${e.message}`);
            await refund.save();
            await notifyAdmins({ type: "refund", title: "Échec de remboursement", body: `#${refund.receiptNumber} : ${e.message}`, data: { refundId: String(refund._id) } });
            throw new Error("Le remboursement a échoué chez Stripe. L'administrateur a été prévenu.");
        }
        throw e;
    }
}

/** Le vendeur n'a pas répondu à temps → le litige passe automatiquement à l'admin. */
export async function escalateOverdue() {
    const limit = new Date(Date.now() - VENDOR_RESPONSE_DAYS * 24 * 3600 * 1000);
    const overdue = await Refund.find({ status: "requested", createdAt: { $lt: limit } });
    for (const r of overdue) {
        addHistory(r, "escalated", "system", `Le vendeur n'a pas répondu en ${VENDOR_RESPONSE_DAYS} jours : l'équipe StoreApp prend le relais.`);
        await r.save();
        await notify(r.buyerId, { type: "refund", title: "Votre demande est transmise à StoreApp", body: `Commande #${r.receiptNumber} : le vendeur n'a pas répondu, notre équipe va trancher.`, data: { refundId: String(r._id) } });
        await notifyAdmins({ type: "refund", title: "Litige à trancher", body: `#${r.receiptNumber} — vendeur sans réponse`, data: { refundId: String(r._id) } });
    }
}
