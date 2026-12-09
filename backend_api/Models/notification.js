import mongoose from "mongoose";

/**
 * Notification affichée dans l'app (cloche) : dossier vendeur, remboursement, commande, recommandation…
 * data : informations pour ouvrir le bon écran (orderId, applicationId, productIds…).
 */
const notificationSchema = new mongoose.Schema(
    {
        userId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        type: { type: String, required: true }, // application | refund | order | payout | recommendation | account | welcome | admin
        title: { type: String, required: true, maxlength: 140 },
        body: { type: String, default: "", maxlength: 2000 },
        data: { type: mongoose.Schema.Types.Mixed, default: {} },
        read: { type: Boolean, default: false },
    },
    { timestamps: true }
);
notificationSchema.index({ userId: 1, createdAt: -1 });
notificationSchema.index({ userId: 1, read: 1 });

export const Notification = mongoose.model("Notification", notificationSchema);
