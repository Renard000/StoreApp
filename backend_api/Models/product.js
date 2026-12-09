import mongoose from "mongoose";
import { IMAGE_REF_REGEX, MAX_PRODUCT_IMAGES } from "../utils/validation.js";

const productSchema = new mongoose.Schema(
    {
        // Le vendeur propriétaire : indispensable dans une marketplace multi-fournisseurs.
        vendorId: {
            type: mongoose.Schema.Types.ObjectId,
            ref: "User",
            required: true,
            index: true,
        },
        productName: {
            type: String,
            required: [true, "Le nom du produit est obligatoire."],
            trim: true,
            minlength: [2, "Le nom doit contenir au moins 2 caractères."],
        },
        productPrice: {
            type: Number,
            required: [true, "Le prix est obligatoire."],
            min: [0, "Le prix ne peut pas être négatif."],
        },
        quantity: {
            type: Number,
            required: [true, "La quantité est obligatoire."],
            min: [0, "La quantité ne peut pas être négative."],
            validate: { validator: Number.isInteger, message: "La quantité doit être un nombre entier." },
        },
        description: {
            type: String,
            required: [true, "La description est obligatoire."],
            trim: true,
            minlength: [10, "La description doit contenir au moins 10 caractères."],
        },
        category: { type: String, required: [true, "La catégorie est obligatoire."], trim: true },
        subCategory: { type: String, required: [true, "La sous-catégorie est obligatoire."], trim: true },
        images: {
            type: [{
                type: String,
                trim: true,
                match: [IMAGE_REF_REGEX, "Chaque image doit être une URL https://… ou une image téléversée."],
            }],
            validate: {
                validator: (list) => list.length >= 1 && list.length <= MAX_PRODUCT_IMAGES,
                message: `Ajoutez entre 1 et ${MAX_PRODUCT_IMAGES} images.`,
            },
        },
        // Faux par défaut : c'est l'admin qui décide quels produits mettre en avant.
        // Modération par l'admin : un produit publié par un vendeur attend l'approbation avant d'être visible.
        moderation: {
            status: { type: String, enum: ["approved", "pending", "rejected"], default: "approved" },
            reason: { type: String, default: "" },
            reviewedAt: { type: Date, default: null },
        },
        popular: { type: Boolean, default: false },
        recommend: { type: Boolean, default: false },
    },
    { timestamps: true }
);

productSchema.index({ popular: 1, createdAt: -1 });
productSchema.index({ recommend: 1, createdAt: -1 });
productSchema.index({ category: 1, subCategory: 1 });

export const Product = mongoose.model("Product", productSchema);
