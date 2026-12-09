import mongoose from "mongoose";

export const ORDER_STATUSES = ["pending", "paid", "failed", "cancelled"];
/** Suivi par VENDEUR : chaque vendeur prépare et expédie ses propres articles. */
export const FULFILLMENT_STATUSES = ["processing", "shipped", "delivered"];

/**
 * Chaque ligne est une COPIE du produit au moment de l'achat (nom, prix, image).
 * Si le vendeur change son prix ou supprime le produit plus tard, le reçu reste exact.
 */
const orderItemSchema = new mongoose.Schema(
    {
        productId: { type: mongoose.Schema.Types.ObjectId, ref: "Product", required: true },
        vendorId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        productName: { type: String, required: true },
        image: { type: String, default: "" },
        unitPrice: { type: Number, required: true, min: 0 }, // en cents : jamais d'erreur d'arrondi
        quantity: { type: Number, required: true, min: 1 },
        fulfillment: { type: String, enum: FULFILLMENT_STATUSES, default: "processing" },
        deliveredAt: { type: Date, default: null },
        // Versement au vendeur (Stripe Connect), fait APRÈS la livraison.
        transferId: { type: String, default: "" },
        transferredAt: { type: Date, default: null },
        vendorAmount: { type: Number, default: 0 },   // cents versés au vendeur
        platformFee: { type: Number, default: 0 },    // cents gardés par la plateforme
        // Remboursements (cents / unités) déjà effectués sur cette ligne.
        refundedAmount: { type: Number, default: 0 },
        refundedQuantity: { type: Number, default: 0 },
    }
    // Chaque ligne a son propre _id : un remboursement ou une expédition vise une ligne précise.
);

const shippingAddressSchema = new mongoose.Schema(
    {
        fullName: { type: String, required: true, trim: true },
        address: { type: String, required: true, trim: true },
        city: { type: String, required: true, trim: true },
        postalCode: { type: String, required: true, trim: true, uppercase: true },
        phone: { type: String, required: true, trim: true },
    },
    { _id: false }
);

const orderSchema = new mongoose.Schema(
    {
        buyerId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true, index: true },
        receiptNumber: { type: String, required: true, unique: true },
        items: { type: [orderItemSchema], validate: (list) => list.length > 0 },
        total: { type: Number, required: true, min: 0 }, // en cents
        currency: { type: String, default: "cad" },
        status: { type: String, enum: ORDER_STATUSES, default: "pending", index: true },
        // La commande reste « paid » ; ce champ dit si elle a été remboursée en partie ou en totalité.
        refundStatus: { type: String, enum: ["none", "partial", "full"], default: "none" },
        refundedTotal: { type: Number, default: 0 }, // cents
        shippingAddress: { type: shippingAddressSchema, required: true },
        paymentIntentId: { type: String, unique: true, sparse: true },
        paidAt: { type: Date, default: null },
    },
    { timestamps: true }
);

orderSchema.index({ buyerId: 1, createdAt: -1 });
orderSchema.index({ "items.vendorId": 1, status: 1, createdAt: -1 }); // commandes d'un vendeur

export const Order = mongoose.model("Order", orderSchema);
