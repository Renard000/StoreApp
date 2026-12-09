import express from "express";
import multer from "multer";
import { Banner } from "../Models/banner.js";
import { Category } from "../Models/category.js";
import { Product } from "../Models/product.js";
import { SubCategory } from "../Models/sub_category.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { serverError } from "../utils/http.js";
import {
    UPLOADS_URL_PREFIX, UploadError, deleteLocalImages, imageUpload, isLocalImage, saveImage,
} from "../utils/uploads.js";

export const uploadRouter = express.Router();

const canUpload = [requireAuth, requireRole("vendor", "admin")];

/** Une image encore référencée ne doit jamais être supprimée. */
async function isImageInUse(ref) {
    const usages = await Promise.all([
        Banner.exists({ image: ref }),
        Category.exists({ $or: [{ image: ref }, { banner: ref }] }),
        SubCategory.exists({ image: ref }),
        Product.exists({ images: ref }),
    ]);
    return usages.some(Boolean);
}

function uploadErrorResponse(res, err) {
    if (err instanceof multer.MulterError) {
        if (err.code === "LIMIT_FILE_SIZE") return res.status(413).json({ msg: "Image trop lourde (5 Mo maximum)." });
        return res.status(400).json({ msg: "Envoi du fichier invalide." });
    }
    if (err instanceof UploadError) return res.status(400).json({ msg: err.message });
    return serverError(res, err);
}

// Téléverser une image : multipart/form-data, champ « image ». Réponse : { url: "/uploads/<id>.webp" }
// Tout compte connecté peut téléverser une image : les vendeurs (produits) et les demandeurs (pièces du dossier vendeur).
uploadRouter.post("/api/uploads", requireAuth, (req, res) => {
    imageUpload.single("image")(req, res, async (err) => {
        if (err) return uploadErrorResponse(res, err);
        if (!req.file) return res.status(400).json({ msg: "Aucun fichier reçu (champ « image »)." });
        try {
            const url = await saveImage(req.file.buffer);
            return res.status(201).json({ url });
        } catch (e) {
            return uploadErrorResponse(res, e);
        }
    });
});

// Supprimer une image téléversée qui n'est plus utilisée (ex. formulaire abandonné après l'envoi).
uploadRouter.delete("/api/uploads/:name", canUpload, async (req, res) => {
    try {
        const ref = `${UPLOADS_URL_PREFIX}${req.params.name}`;
        if (!isLocalImage(ref)) return res.status(400).json({ msg: "Nom de fichier invalide." });
        if (await isImageInUse(ref)) return res.status(409).json({ msg: "Cette image est encore utilisée." });
        await deleteLocalImages(ref);
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
