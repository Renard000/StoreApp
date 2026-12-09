import crypto from "crypto";
import fs from "fs/promises";
import path from "path";
import multer from "multer";
import sharp from "sharp";

export const UPLOADS_DIR = path.resolve(process.cwd(), "uploads");
export const UPLOADS_URL_PREFIX = "/uploads/";
export const MAX_UPLOAD_BYTES = 5 * 1024 * 1024; // 5 Mo

const ACCEPTED_TYPES = new Set(["image/jpeg", "image/png", "image/webp", "image/gif"]);
const MAX_DIMENSION = 1600; // assez pour un écran de téléphone ou d'ordinateur
const LOCAL_IMAGE = /^\/uploads\/([A-Za-z0-9-]+\.webp)$/;

export class UploadError extends Error {}

/**
 * Réception du fichier en mémoire (jamais écrit tel quel sur le disque) :
 * on le vérifie et on le convertit d'abord.
 */
export const imageUpload = multer({
    storage: multer.memoryStorage(),
    limits: { fileSize: MAX_UPLOAD_BYTES, files: 1 },
    fileFilter: (req, file, cb) =>
        ACCEPTED_TYPES.has(file.mimetype)
            ? cb(null, true)
            : cb(new UploadError("Format accepté : JPG, PNG, WebP ou GIF.")),
});

export async function ensureUploadsDir() {
    await fs.mkdir(UPLOADS_DIR, { recursive: true });
}

/**
 * Convertit l'image en WebP, redimensionnée à 1600 px maximum, puis l'enregistre.
 * - beaucoup plus légère (souvent 5 à 10 fois moins lourde qu'une photo de téléphone) ;
 * - remise à l'endroit selon l'orientation de l'appareil photo ;
 * - métadonnées supprimées (dont la position GPS d'une photo prise au téléphone) ;
 * - nom aléatoire : impossible à deviner, jamais deux fois le même.
 */
export async function saveImage(buffer) {
    const name = `${crypto.randomUUID()}.webp`;
    try {
        await sharp(buffer, { animated: true, limitInputPixels: 40_000_000 })
            .rotate()
            .resize({ width: MAX_DIMENSION, height: MAX_DIMENSION, fit: "inside", withoutEnlargement: true })
            .webp({ quality: 80 })
            .toFile(path.join(UPLOADS_DIR, name));
    } catch {
        throw new UploadError("Ce fichier n'est pas une image valide.");
    }
    return `${UPLOADS_URL_PREFIX}${name}`;
}

export const isLocalImage = (ref) => typeof ref === "string" && LOCAL_IMAGE.test(ref);

/** Supprime du disque les images téléversées (les URL Internet sont ignorées). */
export async function deleteLocalImages(refs) {
    const list = [].concat(refs ?? []).filter(isLocalImage);
    await Promise.allSettled(
        // Le nom vient de l'expression régulière : impossible de sortir du dossier uploads.
        list.map((ref) => fs.unlink(path.join(UPLOADS_DIR, ref.match(LOCAL_IMAGE)[1]))),
    );
}

/** Images présentes avant une modification et absentes après : à supprimer du disque. */
export function removedImages(before, after) {
    const kept = new Set([].concat(after ?? []));
    return [].concat(before ?? []).filter((ref) => !kept.has(ref));
}
