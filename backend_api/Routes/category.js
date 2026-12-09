import express from "express";
import { Category } from "../Models/category.js";
import { Product } from "../Models/product.js";
import { SubCategory } from "../Models/sub_category.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { deleteLocalImages, removedImages } from "../utils/uploads.js";

export const categoryRouter = express.Router();

const adminOnly = [requireAuth, requireRole("admin")];
const NOT_FOUND = "Catégorie introuvable.";
const DUPLICATE = "Une catégorie porte déjà ce nom.";
const EDITABLE = ["name", "image", "banner"];

// Lister (public), par ordre alphabétique.
categoryRouter.get("/api/categories", async (req, res) => {
    try {
        return res.json(await Category.find().sort({ name: 1 }).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

// Lire une catégorie (public).
categoryRouter.get("/api/categories/:id", validateObjectId, async (req, res) => {
    try {
        const category = await Category.findById(req.params.id).lean();
        return category ? res.json(category) : notFound(res, NOT_FOUND);
    } catch (e) {
        return serverError(res, e);
    }
});

// Créer (admin).
categoryRouter.post("/api/categories", adminOnly, async (req, res) => {
    try {
        const { name, image, banner } = req.body;
        const category = await new Category({ name, image, banner }).save();
        return res.status(201).json(category);
    } catch (e) {
        return handleError(res, e, DUPLICATE);
    }
});

// Modifier (admin). Un changement de nom est répercuté sur les sous-catégories et les produits.
categoryRouter.patch("/api/categories/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const category = await Category.findById(req.params.id);
        if (!category) return notFound(res, NOT_FOUND);

        const oldName = category.name;
        const oldImages = [category.image, category.banner];
        for (const key of EDITABLE) if (req.body[key] !== undefined) category[key] = req.body[key];
        await category.save();

        if (oldName !== category.name) {
            await Promise.all([
                SubCategory.updateMany({ categoryId: category._id }, { categoryName: category.name }),
                Product.updateMany({ category: oldName }, { category: category.name }),
            ]);
        }
        await deleteLocalImages(removedImages(oldImages, [category.image, category.banner]));
        return res.json(category);
    } catch (e) {
        return handleError(res, e, DUPLICATE);
    }
});

// Supprimer (admin). Refusé tant que la catégorie contient des sous-catégories ou des produits.
categoryRouter.delete("/api/categories/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const category = await Category.findById(req.params.id);
        if (!category) return notFound(res, NOT_FOUND);

        const [hasSubCategories, hasProducts] = await Promise.all([
            SubCategory.exists({ categoryId: category._id }),
            Product.exists({ category: category.name }),
        ]);
        if (hasSubCategories || hasProducts) {
            return res.status(409).json({
                msg: "Cette catégorie contient encore des sous-catégories ou des produits. Supprimez-les d'abord.",
            });
        }

        await category.deleteOne();
        await deleteLocalImages([category.image, category.banner]);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
