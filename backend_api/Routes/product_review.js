import express from "express";
import mongoose from "mongoose";
import { Product } from "../Models/product.js";
import { ProductReview } from "../Models/product_review.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";

export const productReviewRouter = express.Router();

const NOT_FOUND = "Avis introuvable.";

// Créer un avis : il faut être connecté. L'auteur vient du jeton, jamais du body.
productReviewRouter.post("/api/products/:productId/reviews", requireAuth, async (req, res) => {
    try {
        const { productId } = req.params;
        if (!mongoose.isValidObjectId(productId)) return res.status(400).json({ msg: "Identifiant invalide." });
        if (!(await Product.exists({ _id: productId }))) return notFound(res, "Produit introuvable.");

        const review = await new ProductReview({
            buyerId: req.user._id,
            email: req.user.email,
            fullName: req.user.fullName,
            productId,
            rating: req.body.rating,
            review: req.body.review,
        }).save();
        return res.status(201).json(review);
    } catch (e) {
        return handleError(res, e, "Vous avez déjà évalué ce produit.");
    }
});

// Lister les avis d'un produit (public), les plus récents d'abord.
productReviewRouter.get("/api/products/:productId/reviews", async (req, res) => {
    try {
        const { productId } = req.params;
        if (!mongoose.isValidObjectId(productId)) return res.status(400).json({ msg: "Identifiant invalide." });
        const reviews = await ProductReview.find({ productId })
            .select("-email") // l'adresse de l'acheteur n'est pas publique
            .sort({ createdAt: -1 })
            .lean();
        return res.json(reviews);
    } catch (e) {
        return serverError(res, e);
    }
});

// Modifier SON avis.
productReviewRouter.patch("/api/reviews/:id", requireAuth, validateObjectId, async (req, res) => {
    try {
        const review = await ProductReview.findById(req.params.id);
        if (!review) return notFound(res, NOT_FOUND);
        if (!review.buyerId.equals(req.user._id)) return res.status(403).json({ msg: "Cet avis ne vous appartient pas." });

        if (req.body.rating !== undefined) review.rating = req.body.rating;
        if (req.body.review !== undefined) review.review = req.body.review;
        await review.save();
        return res.json(review);
    } catch (e) {
        return handleError(res, e);
    }
});

// Supprimer SON avis (ou n'importe lequel pour l'admin : modération).
productReviewRouter.delete("/api/reviews/:id", requireAuth, validateObjectId, async (req, res) => {
    try {
        const review = await ProductReview.findById(req.params.id);
        if (!review) return notFound(res, NOT_FOUND);
        if (req.user.role !== "admin" && !review.buyerId.equals(req.user._id)) {
            return res.status(403).json({ msg: "Cet avis ne vous appartient pas." });
        }
        await review.deleteOne();
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
