import mongoose from "mongoose";
import { imageField } from "../utils/validation.js";

const subCategorySchema = new mongoose.Schema(
    {
        // Vraie référence vers une catégorie : MongoDB sait à quoi l'identifiant correspond.
        categoryId: {
            type: mongoose.Schema.Types.ObjectId,
            ref: "Category",
            required: true,
        },
        // Copie du nom pour filtrer vite par nom (rempli par le serveur, jamais par le client).
        categoryName: { type: String, required: true, trim: true },
        image: imageField("L'image"),
        subCategoryName: {
            type: String,
            required: [true, "Le nom de la sous-catégorie est obligatoire."],
            trim: true,
            minlength: [2, "Le nom doit contenir au moins 2 caractères."],
        },
    },
    { timestamps: true }
);

// Une même sous-catégorie ne peut pas exister deux fois dans la même catégorie.
subCategorySchema.index({ categoryId: 1, subCategoryName: 1 }, { unique: true });
subCategorySchema.index({ categoryName: 1 });

export const SubCategory = mongoose.model("SubCategory", subCategorySchema);
