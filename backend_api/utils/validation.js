/**
 * Une image est soit une URL Internet (https://…), soit une image téléversée sur ce serveur (/uploads/<id>.webp).
 * On stocke un CHEMIN relatif pour les images téléversées : chaque client (émulateur, téléphone, panneau web)
 * y ajoute sa propre adresse du serveur. Une URL absolue ne marcherait que pour un seul d'entre eux.
 */
export const IMAGE_REF_REGEX = /^(https?:\/\/[^\s]+|\/uploads\/[A-Za-z0-9-]+\.webp)$/i;

export const MAX_PRODUCT_IMAGES = 8;

/** Définition de champ Mongoose réutilisable pour une image obligatoire. */
export const imageField = (label) => ({
    type: String,
    required: [true, `${label} est obligatoire.`],
    trim: true,
    match: [IMAGE_REF_REGEX, `${label} doit être une URL https://… ou une image téléversée.`],
});
