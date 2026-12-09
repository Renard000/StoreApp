import mongoose from "mongoose";

const productReviewSchema = new mongoose.Schema(
    {
        buyerId: { type: mongoose.Schema.Types.ObjectId, ref: "User", required: true },
        productId: { type: mongoose.Schema.Types.ObjectId, ref: "Product", required: true },
        // Copiés depuis le compte connecté par la route, jamais depuis req.body.
        email: { type: String, required: true },
        fullName: { type: String, required: true },
        rating: {
            type: Number,
            required: [true, "La note est obligatoire."],
            min: [1, "La note minimale est 1."],
            max: [5, "La note maximale est 5."],
            validate: { validator: Number.isInteger, message: "La note doit être un nombre entier." },
        },
        review: {
            type: String,
            required: [true, "Le commentaire est obligatoire."],
            trim: true,
            maxlength: [1000, "Le commentaire ne doit pas dépasser 1000 caractères."],
        },
    },
    { timestamps: true }
);

// Un acheteur ne peut évaluer un produit qu'une seule fois.
productReviewSchema.index({ buyerId: 1, productId: 1 }, { unique: true });
// Accélère l'affichage des avis d'un produit, du plus récent au plus ancien.
productReviewSchema.index({ productId: 1, createdAt: -1 });

export const ProductReview = mongoose.model("ProductReview", productReviewSchema);
