import express from "express";
import { Banner } from "../Models/banner.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { deleteLocalImages, removedImages } from "../utils/uploads.js";

export const bannerRouter = express.Router();

const adminOnly = [requireAuth, requireRole("admin")];
const NOT_FOUND = "Bannière introuvable.";

// Lister (public), les plus récentes d'abord.
bannerRouter.get("/api/banners", async (req, res) => {
    try {
        return res.json(await Banner.find().sort({ createdAt: -1 }).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

// Lire une bannière (public).
bannerRouter.get("/api/banners/:id", validateObjectId, async (req, res) => {
    try {
        const banner = await Banner.findById(req.params.id).lean();
        return banner ? res.json(banner) : notFound(res, NOT_FOUND);
    } catch (e) {
        return serverError(res, e);
    }
});

// Créer (admin).
bannerRouter.post("/api/banners", adminOnly, async (req, res) => {
    try {
        const banner = await new Banner({ image: req.body.image }).save();
        return res.status(201).json(banner);
    } catch (e) {
        return handleError(res, e);
    }
});

// Modifier (admin). L'ancienne image téléversée est supprimée du disque si elle est remplacée.
bannerRouter.patch("/api/banners/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const banner = await Banner.findById(req.params.id);
        if (!banner) return notFound(res, NOT_FOUND);

        const before = banner.image;
        if (req.body.image !== undefined) banner.image = req.body.image;
        await banner.save();

        await deleteLocalImages(removedImages(before, banner.image));
        return res.json(banner);
    } catch (e) {
        return handleError(res, e);
    }
});

// Supprimer (admin), avec son image.
bannerRouter.delete("/api/banners/:id", adminOnly, validateObjectId, async (req, res) => {
    try {
        const banner = await Banner.findByIdAndDelete(req.params.id);
        if (!banner) return notFound(res, NOT_FOUND);
        await deleteLocalImages(banner.image);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
