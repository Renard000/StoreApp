import { Order } from "../Models/order.js";
import { User } from "../Models/User.js";
import { CURRENCY, stripe } from "./stripe.js";

/** Commission de la plateforme, en % (fichier .env : PLATFORM_FEE_PERCENT=10). */
export const FEE_PERCENT = Math.min(50, Math.max(0, Number(process.env.PLATFORM_FEE_PERCENT ?? 10)));

export function splitAmount(grossCents) {
    const fee = Math.round((grossCents * FEE_PERCENT) / 100);
    return { fee, net: grossCents - fee };
}

/**
 * Verse au vendeur sa part d'une commande, UNIQUEMENT pour ses articles livrés et pas encore versés.
 * - source_transaction : le transfert est lié au paiement du client (fonds garantis, même si le solde est vide) ;
 * - idempotencyKey : jamais deux virements pour la même commande et le même vendeur, même en cas de double appel.
 * Retourne { paid: cents } ou { skipped: raison }.
 */
export async function payVendorForOrder(orderId, vendorId) {
    const vendor = await User.findById(vendorId).select("stripeAccountId payoutsEnabled").lean();
    if (!vendor?.stripeAccountId || !vendor.payoutsEnabled) return { skipped: "vendor_not_connected" };

    const order = await Order.findById(orderId);
    if (!order || order.status !== "paid") return { skipped: "order_not_paid" };

    const due = order.items.filter((i) =>
        String(i.vendorId) === String(vendorId) && i.fulfillment === "delivered" && !i.transferId
        && i.unitPrice * i.quantity - (i.refundedAmount ?? 0) > 0);
    if (due.length === 0) return { skipped: "nothing_due" };

    // Les montants déjà remboursés au client ne sont jamais versés au vendeur.
    const lineNet = (i) => i.unitPrice * i.quantity - (i.refundedAmount ?? 0);
    const gross = due.reduce((sum, i) => sum + lineNet(i), 0);
    const { fee, net } = splitAmount(gross);
    if (net <= 0) return { skipped: "zero_amount" };

    const intent = await stripe.paymentIntents.retrieve(order.paymentIntentId);
    const transfer = await stripe.transfers.create(
        {
            amount: net,
            currency: CURRENCY,
            destination: vendor.stripeAccountId,
            source_transaction: typeof intent.latest_charge === "string" ? intent.latest_charge : intent.latest_charge?.id,
            transfer_group: `order-${order._id}`,
            metadata: { orderId: String(order._id), vendorId: String(vendorId), receipt: order.receiptNumber },
        },
        { idempotencyKey: `transfer-${order._id}-${vendorId}-${due.map((i) => i._id).join(".")}` },
    );

    // Répartition de la commission sur les lignes (pour l'historique « Mes gains »).
    let feeLeft = fee;
    due.forEach((item, index) => {
        const line = lineNet(item);
        const lineFee = index === due.length - 1 ? feeLeft : Math.round((line * FEE_PERCENT) / 100);
        feeLeft -= lineFee;
        item.platformFee = lineFee;
        item.vendorAmount = line - lineFee;
        item.transferId = transfer.id;
        item.transferredAt = new Date();
    });
    await order.save();
    return { paid: net, transferId: transfer.id };
}

/** Quand un vendeur termine son inscription Stripe : on lui verse tout ce qui était livré et en attente. */
export async function payAllDueForVendor(vendorId) {
    const orders = await Order.find({
        status: "paid",
        items: { $elemMatch: { vendorId, fulfillment: "delivered", transferId: { $in: ["", null] } } },
    }).select("_id").lean();
    for (const o of orders) {
        try { await payVendorForOrder(o._id, vendorId); } catch (e) { console.error("Versement échoué", o._id, e.message); }
    }
}
