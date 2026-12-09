import { geocodeUser } from "../utils/geocode.js";
import express from "express";
import mongoose from "mongoose";
import { Product } from "../Models/product.js";
import { User } from "../Models/User.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";

export const userRouter = express.Router();

const PROFILE_FIELDS = ["fullName", "state", "city", "locality", "phone"];

// ---------- Mon profil ----------
// req.user est déjà chargé par requireAuth, sans le mot de passe.
userRouter.get("/api/me", requireAuth, (req, res) => res.json(req.user));

userRouter.patch("/api/me", requireAuth, async (req, res) => {
    try {
        const user = await User.findById(req.user._id);
        if (!user) return notFound(res, "Compte introuvable.");
        // Liste blanche : impossible de changer son rôle, son courriel ou son mot de passe ici.
        for (const key of PROFILE_FIELDS) {
            if (typeof req.body[key] === "string") user[key] = req.body[key].trim().slice(0, 100);
        }
        const addressChanged = user.isModified("city") || user.isModified("state") || user.isModified("locality");
        await user.save();
        // Nouvelle adresse → nouvelle position sur la carte de l'admin (en arrière-plan).
        if (addressChanged) geocodeUser(user._id).catch(() => {});
        const { password: _password, ...profile } = user.toObject();
        return res.json(profile);
    } catch (e) {
        return handleError(res, e);
    }
});

// ---------- Devenir vendeur / modifier sa boutique ----------
// Un acheteur ouvre sa boutique en choisissant un nom. Un admin garde son rôle.
userRouter.post("/api/me/store", requireAuth, async (req, res) => {
    try {
        const storeName = typeof req.body.storeName === "string" ? req.body.storeName.trim().slice(0, 60) : "";
        if (storeName.length < 2) return res.status(400).json({ msg: "Le nom de la boutique doit contenir au moins 2 caractères." });
        // Devenir vendeur passe désormais par un dossier validé par l'admin (POST /api/vendor-applications).
        if (!["vendor", "admin"].includes(req.user.role)) {
            return res.status(403).json({ msg: "Pour vendre, déposez un dossier vendeur : l'équipe StoreApp l'examinera." });
        }
        const user = await User.findById(req.user._id);
        if (!user) return notFound(res, "Compte introuvable.");
        user.storeName = storeName;
        if (typeof req.body.storeDescription === "string") user.storeDescription = req.body.storeDescription.trim().slice(0, 300);
        await user.save();
        const { password: _password, ...profile } = user.toObject();
        return res.json(profile);
    } catch (e) {
        return handleError(res, e);
    }
});

/**
 * Une boutique = un vendeur qui a au moins un produit.
 * Une seule agrégation MongoDB calcule le nombre de produits et l'image de couverture de chaque vendeur.
 */
async function storeStats(match = {}) {
    return Product.aggregate([
        { $match: match },
        { $sort: { createdAt: -1 } },
        {
            $group: {
                _id: "$vendorId",
                productCount: { $sum: 1 },
                image: { $first: { $arrayElemAt: ["$images", 0] } },
            },
        },
        { $sort: { productCount: -1 } },
        { $limit: 200 },
    ]);
}

async function toStores(stats) {
    const users = await User.find({ _id: { $in: stats.map((s) => s._id) } })
        .select("fullName storeName storeDescription city state")
        .lean();
    const byId = new Map(users.map((u) => [String(u._id), u]));
    return stats
        .filter((s) => byId.has(String(s._id)))
        .map((s) => {
            const user = byId.get(String(s._id));
            return {
                _id: s._id,
                name: user.storeName || user.fullName,
                description: user.storeDescription ?? "",
                city: user.city ?? "",
                state: user.state ?? "",
                productCount: s.productCount,
                image: s.image ?? "",
            };
        });
}

// ---------- Boutiques (public) ----------
userRouter.get("/api/vendors", async (req, res) => {
    try {
        return res.json(await toStores(await storeStats()));
    } catch (e) {
        return serverError(res, e);
    }
});

userRouter.get("/api/vendors/:id", validateObjectId, async (req, res) => {
    try {
        const vendorId = new mongoose.Types.ObjectId(req.params.id);
        const [store] = await toStores(await storeStats({ vendorId }));
        return store ? res.json(store) : notFound(res, "Boutique introuvable.");
    } catch (e) {
        return serverError(res, e);
    }
});
