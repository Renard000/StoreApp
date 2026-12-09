import mongoose from "mongoose";

/**
 * Demande de suppression de compte (Loi 25 au Québec, LPRPDE au Canada, RGPD, exigence Google Play).
 * pending → completed (données personnelles effacées) | rejected (raison) | cancelled (par l'utilisateur)
 */
export const DELETION_STATUSES = ["pending", "completed", "rejected", "cancelled"];

const deletionRequestSchema = new mongoose.Schema(
    {
        userId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true, index: true },
        // Copie : après l'anonymisation, l'admin sait encore de qui il s'agissait.
        email: { type: String, default: "" },
        fullName: { type: String, default: "" },
        reason: { type: String, default: "", maxlength: 1000 },
        status: { type: String, enum: DELETION_STATUSES, default: "pending", index: true },
        decisionNote: { type: String, default: "" },
        history: [{ status: String, note: { type: String, default: "" }, by: String, at: { type: Date, default: Date.now }, _id: false }],
        completedAt: { type: Date, default: null },
    },
    { timestamps: true }
);

export const DeletionRequest = mongoose.model("DeletionRequest", deletionRequestSchema);
