import express from "express";
import mongoose from "mongoose";
import { Product } from "../Models/product.js";
import { ProductReview } from "../Models/product_review.js";
import { optionalAuth, requireAuth, requireRole } from "../middleware/auth.js";
import { track } from "../utils/activity.js";
import { publish } from "../utils/live.js";
import { notify, notifyAdmins } from "../utils/notify.js";
import { VISIBLE } from "../utils/recommend.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { deleteLocalImages, removedImages } from "../utils/uploads.js";

export const productRouter = express.Router();

const HOME_LIST_LIMIT = 20;
const MAX_PAGE_SIZE = 50;
const NOT_FOUND = "Produit introuvable.";
const canSell = [requireAuth, requireRole("vendor", "admin")];

// Champs qu'un vendeur peut modifier sur SES produits. La mise en avant reste réservée à l'admin.
const EDITABLE = ["productName", "productPrice", "quantity", "description", "category", "subCategory", "images"];
const ADMIN_ONLY = ["popular", "recommend"];

/** Échappe les caractères spéciaux : la recherche de l'utilisateur ne devient jamais une expression régulière. */
const escapeRegex = (value) => value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");

/** Un vendeur ne touche qu'à ses propres produits ; l'admin à tous. */
const canEdit = (user, product) => user.role === "admin" || product.vendorId.equals(user._id);

// Créer (vendeur ou admin).
productRouter.post("/api/products", canSell, async (req, res) => {
    try {
        const data = Object.fromEntries(EDITABLE.map((key) => [key, req.body[key]]));
        // Produit d'un vendeur : en attente d'approbation par l'admin. Produit de l'admin : publié directement.
        const isAdmin = req.user.role === "admin";
        const product = await new Product({
            ...data,
            vendorId: req.user._id,
            moderation: { status: isAdmin ? "approved" : "pending" },
        }).save();
        if (!isAdmin) {
            publish("product_submitted", { productId: String(product._id), name: product.productName, vendorId: String(req.user._id) });
            notifyAdmins({ type: "moderation", title: "Nouveau produit à approuver", body: `« ${product.productName} »`, data: { productId: String(product._id) } });
            notify(req.user._id, { type: "moderation", title: "Produit envoyé pour validation", body: `« ${product.productName} » sera visible dès son approbation.`, data: { productId: String(product._id) } });
        }
        return res.status(201).json(product);
    } catch (e) {
        return handleError(res, e);
    }
});

/** Paramètre texte facultatif de l'URL : un tableau ou un objet envoyé à la place est ignoré (anti-injection). */
const textParam = (value, max = 100) => (typeof value === "string" ? value.trim().slice(0, max) : "");

// Lister avec pagination, recherche et filtres :
// GET /api/products?page=1&limit=10&q=casque&category=Électronique&subCategory=Audio&vendorId=<id>
productRouter.get("/api/products", optionalAuth, async (req, res) => {
    try {
        const page = Math.max(1, Number.parseInt(req.query.page, 10) || 1);
        const limit = Math.min(MAX_PAGE_SIZE, Math.max(1, Number.parseInt(req.query.limit, 10) || 10));
        const q = textParam(req.query.q);
        const category = textParam(req.query.category);
        const subCategory = textParam(req.query.subCategory);
        const vendorId = textParam(req.query.vendorId, 24);
        if (vendorId && !mongoose.isValidObjectId(vendorId)) {
            return res.status(400).json({ msg: "Identifiant de boutique invalide." });
        }

        const filter = {};
        if (q) filter.productName = { $regex: escapeRegex(q), $options: "i" };
        if (category) filter.category = category;       // utilise l'index { category, subCategory }
        if (subCategory) filter.subCategory = subCategory;
        if (vendorId) filter.vendorId = vendorId; // produits d'une boutique (index vendorId)
        // Les produits en attente / refusés ne sont visibles que par leur vendeur (sa propre boutique) et l'admin.
        const seesAll = req.user && (req.user.role === "admin" || (vendorId && String(req.user._id) === vendorId));
        if (!seesAll) Object.assign(filter, VISIBLE);

        const [items, total] = await Promise.all([
            Product.find(filter).sort({ createdAt: -1 }).skip((page - 1) * limit).limit(limit).lean(),
            Product.countDocuments(filter),
        ]);
        // Tendances : recherches (avec le nombre de résultats → « recherches sans résultat ») et catégories parcourues.
        if (req.user && page === 1) {
            if (q) track(req.user._id, "search", { query: q.toLowerCase(), resultCount: total, category });
            else if (category && !vendorId) track(req.user._id, "browse", { category, subCategory });
        }
        return res.json({ items, total, page, pages: Math.max(1, Math.ceil(total / limit)) });
    } catch (e) {
        return serverError(res, e);
    }
});

/** Liste publique filtrée, triée du plus récent au plus ancien. */
function listProducts(filter) {
    return async (req, res) => {
        try {
            return res.json(await Product.find({ ...filter, ...VISIBLE }).sort({ createdAt: -1 }).limit(HOME_LIST_LIMIT).lean());
        } catch (e) {
            return serverError(res, e);
        }
    };
}

// Ces deux routes DOIVENT être déclarées avant /api/products/:id, sinon « popular » serait pris pour un id.
productRouter.get("/api/products/popular", listProducts({ popular: true }));
productRouter.get("/api/products/recommended", listProducts({ recommend: true }));

// Lire un produit (public).
productRouter.get("/api/products/:id", optionalAuth, validateObjectId, async (req, res) => {
    try {
        const product = await Product.findById(req.params.id).lean();
        if (!product) return notFound(res, NOT_FOUND);
        const owner = req.user && (req.user.role === "admin" || String(product.vendorId) === String(req.user._id));
        if (!owner && ["pending", "rejected"].includes(product.moderation?.status)) return notFound(res, NOT_FOUND);
        if (req.user && !owner) track(req.user._id, "view", { productId: product._id, category: product.category, subCategory: product.subCategory });
        return res.json(product);
    } catch (e) {
        return serverError(res, e);
    }
});

// Modifier (le vendeur propriétaire ou l'admin). Seuls les champs envoyés changent.
productRouter.patch("/api/products/:id", canSell, validateObjectId, async (req, res) => {
    try {
        const product = await Product.findById(req.params.id);
        if (!product) return notFound(res, NOT_FOUND);
        if (!canEdit(req.user, product)) return res.status(403).json({ msg: "Ce produit ne vous appartient pas." });

        const oldImages = [...product.images];
        for (const key of EDITABLE) if (req.body[key] !== undefined) product[key] = req.body[key];
        for (const key of ADMIN_ONLY) {
            if (typeof req.body[key] !== "boolean") continue;
            if (req.user.role !== "admin") return res.status(403).json({ msg: "Seul l'administrateur peut mettre un produit en avant." });
            product[key] = req.body[key];
        }
        // Un produit refusé et corrigé par son vendeur repart en validation.
        const resubmitted = req.user.role !== "admin" && product.moderation?.status === "rejected";
        if (resubmitted) product.moderation = { status: "pending", reason: "" };
        await product.save();
        if (resubmitted) notifyAdmins({ type: "moderation", title: "Produit corrigé à revoir", body: `« ${product.productName} »`, data: { productId: String(product._id) } });

        await deleteLocalImages(removedImages(oldImages, product.images));
        return res.json(product);
    } catch (e) {
        return handleError(res, e);
    }
});

// Supprimer (le vendeur propriétaire ou l'admin), avec ses avis et ses images.
productRouter.delete("/api/products/:id", canSell, validateObjectId, async (req, res) => {
    try {
        const product = await Product.findById(req.params.id);
        if (!product) return notFound(res, NOT_FOUND);
        if (!canEdit(req.user, product)) return res.status(403).json({ msg: "Ce produit ne vous appartient pas." });

        await product.deleteOne();
        await Promise.all([
            ProductReview.deleteMany({ productId: product._id }),
            deleteLocalImages(product.images),
        ]);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
