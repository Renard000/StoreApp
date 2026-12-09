import mongoose from "mongoose";

/**
 * Une conversation = un acheteur + un vendeur (une seule par paire).
 * lastMessage / lastAt / unread : la liste des discussions s'affiche sans lire les messages.
 */
const conversationSchema = new mongoose.Schema(
    {
        buyerId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        vendorId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        // Produit à l'origine de la discussion (affiché en tête du chat).
        productId: { type: mongoose.Schema.Types.ObjectId, ref: "Product", default: null },
        lastMessage: { type: String, default: "" },
        lastAt: { type: Date, default: Date.now },
        unreadBuyer: { type: Number, default: 0 },
        unreadVendor: { type: Number, default: 0 },
    },
    { timestamps: true }
);

conversationSchema.index({ buyerId: 1, vendorId: 1 }, { unique: true });
conversationSchema.index({ buyerId: 1, lastAt: -1 });
conversationSchema.index({ vendorId: 1, lastAt: -1 });

export const Conversation = mongoose.model("Conversation", conversationSchema);

const messageSchema = new mongoose.Schema(
    {
        conversationId: { type: mongoose.Schema.Types.ObjectId, ref: "Conversation", required: true },
        senderId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        text: {
            type: String,
            required: [true, "Le message est vide."],
            trim: true,
            maxlength: [2000, "Message trop long (2000 caractères maximum)."],
        },
    },
    { timestamps: true }
);

messageSchema.index({ conversationId: 1, createdAt: 1 });

export const Message = mongoose.model("Message", messageSchema);
