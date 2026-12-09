import mongoose from "mongoose";

/**
 * Journal des actions d'un client (recherches, consultations, panier, favoris, achats).
 * Sert aux tendances de l'admin et à l'algorithme de recommandation. Supprimé après 180 jours.
 */
export const ACTIVITY_TYPES = ["search", "browse", "view", "favorite", "add_to_cart", "purchase"];

const activitySchema = new mongoose.Schema({
    userId: { type: mongoose.Schema.Types.ObjectId, ref: "User", default: null },
    type: { type: String, enum: ACTIVITY_TYPES, required: true },
    productId: { type: mongoose.Schema.Types.ObjectId, ref: "Product", default: null },
    category: { type: String, default: "" },
    subCategory: { type: String, default: "" },
    query: { type: String, default: "" },
    resultCount: { type: Number, default: null },
    quantity: { type: Number, default: 1 },
    at: { type: Date, default: Date.now },
});
activitySchema.index({ userId: 1, at: -1 });
activitySchema.index({ type: 1, at: -1 });
activitySchema.index({ productId: 1, type: 1 });
activitySchema.index({ at: 1 }, { expireAfterSeconds: 180 * 24 * 3600 });

export const Activity = mongoose.model("Activity", activitySchema);
