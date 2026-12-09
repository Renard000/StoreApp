import mongoose from "mongoose";

/**
 * Demande de remboursement. Une demande = une commande + UN vendeur (le vendeur concerné décide).
 *
 * requested ──(vendeur accepte)──────────────► refunded
 *     │                                          ▲
 *     ├──(vendeur refuse)──► rejected_by_vendor ─┤──(acheteur conteste)──► escalated ──(admin)──► refunded | rejected
 *     ├──(pas de réponse en 3 jours)──────────────────────────────────────► escalated
 *     ├──(pas encore expédié)──► refunded automatiquement (annulation)
 *     └──(acheteur annule)──► cancelled
 * failed : Stripe a refusé (l'admin peut relancer).
 */
export const REFUND_STATUSES = ["requested", "rejected_by_vendor", "escalated", "refunded", "rejected", "cancelled", "failed"];
export const REFUND_OPEN = ["requested", "rejected_by_vendor", "escalated", "failed"];
export const REFUND_REASONS = ["not_received", "damaged", "wrong_item", "not_as_described", "changed_mind", "cancel_before_shipping", "other"];

const refundSchema = new mongoose.Schema(
    {
        orderId: { type: mongoose.Schema.Types.ObjectId, ref: "Order", required: true, index: true },
        buyerId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true, index: true },
        vendorId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true, index: true },
        receiptNumber: { type: String, default: "" },
        items: [
            {
                itemId: mongoose.Schema.Types.ObjectId, // _id de la ligne dans la commande
                productId: mongoose.Schema.Types.ObjectId,
                productName: String,
                image: String,
                unitPrice: Number, // cents
                quantity: Number,
                _id: false,
            },
        ],
        requestedAmount: { type: Number, required: true }, // cents
        refundedAmount: { type: Number, default: 0 },      // cents réellement remboursés
        reason: { type: String, enum: REFUND_REASONS, required: true },
        details: { type: String, default: "", maxlength: 1000 },
        restock: { type: Boolean, default: false },
        status: { type: String, enum: REFUND_STATUSES, default: "requested", index: true },
        decidedBy: { type: String, enum: ["", "vendor", "admin", "system"], default: "" },
        decisionNote: { type: String, default: "" },
        stripeRefundId: { type: String, default: "" },
        transferReversalId: { type: String, default: "" },
        history: [
            {
                status: String,
                note: { type: String, default: "" },
                by: { type: String, enum: ["buyer", "vendor", "admin", "system"], default: "system" },
                at: { type: Date, default: Date.now },
                _id: false,
            },
        ],
    },
    { timestamps: true }
);

export const Refund = mongoose.model("Refund", refundSchema);
