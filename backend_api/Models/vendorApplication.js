import mongoose from "mongoose";

/**
 * Dossier « Devenir vendeur ». Chaque changement d'étape est ajouté à `history` :
 * l'utilisateur voit tout le parcours, jusqu'au verdict final.
 *
 * submitted → under_review → (needs_info → submitted …) → approved | rejected
 * withdrawn : l'utilisateur a retiré sa demande.
 */
export const APPLICATION_STATUSES = ["submitted", "under_review", "needs_info", "approved", "rejected", "withdrawn"];
export const OPEN_STATUSES = ["submitted", "under_review", "needs_info"];

const addressSchema = new mongoose.Schema(
    {
        line1: { type: String, default: "", trim: true },
        city: { type: String, default: "", trim: true },
        state: { type: String, default: "", trim: true },
        postalCode: { type: String, default: "", trim: true },
        country: { type: String, default: "Canada", trim: true },
    },
    { _id: false }
);

const vendorApplicationSchema = new mongoose.Schema(
    {
        userId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true, index: true },
        storeName: { type: String, trim: true, maxlength: 60, default: "" },
        description: { type: String, trim: true, maxlength: 500, default: "" },
        businessType: { type: String, enum: ["individual", "company"], default: "individual" },
        legalName: { type: String, trim: true, maxlength: 120, default: "" },
        businessNumber: { type: String, trim: true, maxlength: 40, default: "" },
        phone: { type: String, trim: true, maxlength: 30, default: "" },
        address: { type: addressSchema, default: () => ({}) },
        categories: { type: [String], default: [] },
        documents: {
            identity: { type: String, default: "" },           // pièce d'identité
            proofOfAddress: { type: String, default: "" },     // justificatif de domicile
            businessRegistration: { type: String, default: "" }, // entreprise seulement
        },
        acceptTerms: { type: Boolean, default: false },

        status: { type: String, enum: APPLICATION_STATUSES, default: "submitted", index: true },
        missing: { type: [String], default: [] },   // pièces / champs à compléter (needs_info)
        decisionReason: { type: String, default: "" },
        history: [
            {
                status: String,
                note: { type: String, default: "" },
                by: { type: String, enum: ["user", "admin", "system"], default: "system" },
                at: { type: Date, default: Date.now },
                _id: false,
            },
        ],
        reviewedBy: { type: mongoose.Schema.Types.ObjectId, ref: "User", default: null },
        decidedAt: { type: Date, default: null },
    },
    { timestamps: true }
);

export const VendorApplication = mongoose.model("VendorApplication", vendorApplicationSchema);
