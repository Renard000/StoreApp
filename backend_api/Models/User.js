import mongoose from "mongoose";

/** Règles partagées : utilisées par le schéma ET par la route. Identiques à FormValidator.kt. */
export const EMAIL_REGEX = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
export const PASSWORD_REGEX = /^(?=.*[a-z])(?=.*[A-Z])(?=.*\d)(?=.*[^\w\s]).{8,}$/;
export const MIN_NAME_LENGTH = 2;

/** Rôles de la marketplace. */
export const ROLES = ["buyer", "vendor", "admin"];

const userSchema = new mongoose.Schema(
    {
        fullName: {
            type: String,
            required: [true, "Le nom complet est obligatoire."],
            trim: true,
            minlength: [MIN_NAME_LENGTH, "Le nom doit contenir au moins 2 caractères."],
        },
        email: {
            type: String,
            required: [true, "Le courriel est obligatoire."],
            unique: true,
            trim: true,
            lowercase: true,
            match: [EMAIL_REGEX, "Format de courriel invalide."],
        },
        // Jamais lu depuis req.body : un utilisateur ne peut pas se déclarer admin lui-même.
        role: { type: String, enum: ROLES, default: "buyer" },

        state: { type: String, default: "" },
        city: { type: String, default: "" },
        locality: { type: String, default: "" },

        // Nom de la boutique (vendeurs). Vide → on affiche le nom complet.
        storeName: { type: String, default: "", trim: true, maxlength: 60 },
        // Stripe Connect : compte « Express » du vendeur (jamais ses coordonnées bancaires : elles restent chez Stripe).
        // Gestion par l'admin.
        status: { type: String, enum: ["active", "suspended", "banned", "deleted"], default: "active" },
        statusReason: { type: String, default: "" },
        verified: { type: Boolean, default: false },
        adminNote: { type: String, default: "", maxlength: 1000 },
        phone: { type: String, default: "" },
        // Position déduite de l'adresse du profil (OpenStreetMap) — utilisée par la carte de l'admin.
        location: {
            lat: { type: Number, default: null },
            lng: { type: Number, default: null },
            label: { type: String, default: "" },
            geocodedAt: { type: Date, default: null },
        },
        lastSeenAt: { type: Date, default: null },
        // Vérification du courriel (code à 6 chiffres envoyé par e-mail). Le code n'est jamais stocké en clair.
        emailVerified: { type: Boolean, default: false },
        emailCodeHash: { type: String, default: "", select: false },
        emailCodeExpires: { type: Date, default: null, select: false },
        emailCodeAttempts: { type: Number, default: 0, select: false },
        emailCodeSentAt: { type: Date, default: null, select: false },
        // Connexion Google
        googleId: { type: String, default: "", index: true },
        avatarUrl: { type: String, default: "" },
        authProvider: { type: String, enum: ["password", "google"], default: "password" },
        // Appareils pour les notifications push (Firebase Cloud Messaging) — au plus 10 par compte.
        fcmTokens: { type: [String], default: [], select: false },
        stripeAccountId: { type: String, default: "" },
        payoutsEnabled: { type: Boolean, default: false },
        storeDescription: { type: String, default: "", trim: true, maxlength: 300 },

        // Contient le HASH bcrypt : aucune règle de format ici.
        password: { type: String, required: true },
    },
    { timestamps: true }
);

export const User = mongoose.model("User", userSchema);
