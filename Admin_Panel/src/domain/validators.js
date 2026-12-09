// Règles de validation pures : faciles à tester, mêmes règles que le backend.
const HTTP_URL = /^https?:\/\/[^\s/$.?#][^\s]*$/i;
const EMAIL = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
const LOCAL_IMAGE = /^\/uploads\/[A-Za-z0-9-]+\.webp$/;

export const MAX_IMAGE_BYTES = 5 * 1024 * 1024; // 5 Mo, comme le serveur
export const ACCEPTED_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp', 'image/gif'];

export const text = (value) => (value == null ? '' : String(value).trim());
export const isHttpUrl = (value) => HTTP_URL.test(text(value));
export const isEmail = (value) => EMAIL.test(text(value));

/** Fichier choisi sur l'ordinateur (pas encore envoyé au serveur). */
export const isFile = (value) => typeof File !== 'undefined' && value instanceof File;
/** Image déjà téléversée sur notre serveur : chemin relatif /uploads/<id>.webp */
export const isLocalImage = (value) => LOCAL_IMAGE.test(text(value));
/** Référence d'image enregistrable : URL Internet ou image téléversée. */
export const isImageRef = (value) => isHttpUrl(value) || isLocalImage(value);

/** Normalise une valeur d'image : on garde le fichier tel quel, on nettoie le texte. */
export const imageValue = (value) => (isFile(value) ? value : text(value));

/** Message d'erreur pour une image (fichier ou URL), ou null si elle est valide. */
export function imageError(value, missingMessage = 'Ajoutez une image.') {
  if (isFile(value)) {
    if (!ACCEPTED_IMAGE_TYPES.includes(value.type)) return 'Format accepté : JPG, PNG, WebP ou GIF.';
    if (value.size > MAX_IMAGE_BYTES) return 'Image trop lourde (5 Mo maximum).';
    return null;
  }
  if (!text(value)) return missingMessage;
  return isImageRef(value) ? null : 'Entrez une URL valide (https://…).';
}
