import express from "express";
import mongoose from "mongoose";
import { Product } from "../Models/product.js";
import { optionalAuth, requireAuth } from "../middleware/auth.js";
import { track } from "../utils/activity.js";
import { serverError } from "../utils/http.js";
import { invalidateRecommendations, recommendFor } from "../utils/recommend.js";

export const insightsRouter = express.Router();

/** Actions faites dans l'app (le serveur ne les voit pas autrement) : ajout au panier, favori. */
insightsRouter.post("/api/activity", requireAuth, async (req, res) => {
    try {
        const { type, productId } = req.body ?? {};
        if (!["add_to_cart", "favorite"].includes(type) || !mongoose.isValidObjectId(productId)) return res.status(400).json({ msg: "Événement invalide." });
        const p = await Product.findById(productId).select("category subCategory").lean();
        if (!p) return res.status(204).end();
        track(req.user._id, type, { productId, category: p.category, subCategory: p.subCategory });
        invalidateRecommendations(req.user._id);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});

/** « Recommandés pour vous » : personnalisé si connecté, sélection générale sinon. Renvoie des produits + raison. */
insightsRouter.get("/api/recommendations", optionalAuth, async (req, res) => {
    try {
        const recs = await recommendFor(req.user?._id ?? null, 12);
        return res.json(recs.map((r) => ({ ...r.product, recommendationReason: r.reason })));
    } catch (e) {
        return serverError(res, e);
    }
});
