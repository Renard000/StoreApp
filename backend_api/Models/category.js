import mongoose from "mongoose";
import { imageField } from "../utils/validation.js";

const categorySchema = new mongoose.Schema(
    {
        name: {
            type: String,
            required: [true, "Le nom est obligatoire."],
            unique: true,
            trim: true,
            minlength: [2, "Le nom doit contenir au moins 2 caractères."],
        },
        image: imageField("L'image"),
        banner: imageField("La bannière"),
    },
    { timestamps: true }
);

export const Category = mongoose.model("Category", categorySchema);
