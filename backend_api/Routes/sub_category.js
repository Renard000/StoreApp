import express from "express";
import mongoose from "mongoose";
import { Category } from "../Models/category.js";
import { Product } from "../Models/product.js";
import { SubCategory } from "../Models/sub_category.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { deleteLocalImages, removedImages } from "../utils/uploads.js";

export const subCategoryRouter = express.Router();

const adminOnly = [requireAuth, requireRole("admin")];
const NOT_FOUND = "Sous-catégorie introuvable.";
const DUPLICATE = "Cette sous-catégorie existe déjà dans cette catégorie.";

// Lister toutes les sous-catégories, ou celles d'une catégorie : ?categoryId=<id>
subCategoryRouter.get("/api/subcategories", async (req, res) => {
    try {
        const { categoryId } = req.query;
        if (categoryId !== undefined && !mongoose.isValidObjectId(categoryId)) {
            return res.status(400).json({ msg: "Identifiant de catégorie invalide." });
        }
        const filter = categoryId ? { categoryId } : {};
        return res.json(await SubCategory.find(filter).sort({ categoryName: 1, subCategoryName: 1 }).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

// Sous-catégories d'une catégorie, par son nom (utilisé par l'app mobile).
subCategoryRouter.get("/api/categories/:categoryName/subcategories", async (req, res) => {
    try {
        const subCategories = await SubCategory.find({ categoryName: req.params.categoryName })
            .sort({ subCategoryName: 1 })
            .lean();
        return res.json(subCategories);
    } catch (e) {
        return serverError(res, e);
    }
});

// Lire une sous-catégorie (public).
subCategoryRouter.get("/api/subcategories/:id", validateObjectId, async (req, res) => {
    try {
        const subCategory = await SubCategory.findById(req.params.id).lean();
        return subCategory ? res.json(subCategory) : notFound(res, NOT_FOUND);
    } catch (e) {
        return serverError(res, e);
    }
});

// Créer (admin). Le nom de la catégorie vient de la base, pas du client.
subCategoryRouter.post("/api/subcategories", adminOnly, async (req, res) => {
    try {
        const { categoryId, image, subCategoryName } = req.body;
        if (!mongoose.isValidObjectId(categoryId)) return res.status(400).json({ msg: "Choisissez une catégorie." });

        const category = await Category.findById(categoryId).lean();
        if (!category) return notFound(res, "Catégorie introuvable.");

        const subCategory = await new SubCategory({
            categoryId: category._id,
            categoryName: category.name,
            image,
            subCategoryName,
        }).save();
        return res.status(201).json(subCategory);
    } catch (e) {
        return handleError(res, e, DUPLICATE);
    }
});

// Modifier le nom ou l'image (admin). Un changement de nom est répercuté sur les produits.
subCategoryRouter.patch("/api/subcategories/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const subCategory = await SubCategory.findById(req.params.id);
        if (!subCategory) return notFound(res, NOT_FOUND);

        const oldName = subCategory.subCategoryName;
        const oldImage = subCategory.image;
        if (req.body.subCategoryName !== undefined) subCategory.subCategoryName = req.body.subCategoryName;
        if (req.body.image !== undefined) subCategory.image = req.body.image;
        await subCategory.save();

        if (oldName !== subCategory.subCategoryName) {
            await Product.updateMany(
                { category: subCategory.categoryName, subCategory: oldName },
                { subCategory: subCategory.subCategoryName },
            );
        }
        await deleteLocalImages(removedImages(oldImage, subCategory.image));
        return res.json(subCategory);
    } catch (e) {
        return handleError(res, e, DUPLICATE);
    }
});

// Supprimer (admin). Refusé tant que des produits l'utilisent.
subCategoryRouter.delete("/api/subcategories/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const subCategory = await SubCategory.findById(req.params.id);
        if (!subCategory) return notFound(res, NOT_FOUND);

        const hasProducts = await Product.exists({
            category: subCategory.categoryName,
            subCategory: subCategory.subCategoryName,
        });
        if (hasProducts) {
            return res.status(409).json({ msg: "Des produits utilisent encore cette sous-catégorie. Déplacez-les ou supprimez-les d'abord." });
        }

        await subCategory.deleteOne();
        await deleteLocalImages(subCategory.image);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
