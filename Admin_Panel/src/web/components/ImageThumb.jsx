import { memo, useState } from 'react';
import { isImageRef } from '../../domain/validators';
import { useObjectUrl } from '../hooks/useObjectUrl';

/**
 * Image légère : chargement différé (loading="lazy"), décodage hors du fil principal (decoding="async"),
 * dimensions réservées par le CSS (pas de saut de mise en page), image de secours si l'adresse est cassée.
 * `src` accepte une URL, un chemin /uploads/… ou un fichier local.
 */
export const ImageThumb = memo(function ImageThumb({ src, alt = '', className = '' }) {
  const url = useObjectUrl(src);
  const [failedUrl, setFailedUrl] = useState(null);

  if (!url || failedUrl === url) {
    return (
      <div className={`thumb thumb--empty ${className}`} role="img" aria-label={alt || 'Image indisponible'}>
        <i className="fa-solid fa-image" aria-hidden="true" />
      </div>
    );
  }
  return (
    <img
      className={`thumb ${className}`}
      src={url}
      alt={alt}
      loading="lazy"
      decoding="async"
      onError={() => setFailedUrl(url)}
    />
  );
});

/** Aperçu d'une URL tapée : rien n'est téléchargé tant que l'adresse n'est pas valide. */
export const ImagePreview = memo(function ImagePreview({ src, className = '', label = 'Aperçu' }) {
  return (
    <div className="image-preview">
      <span className="image-preview__label">{label}</span>
      {isImageRef(src)
        ? <ImageThumb src={src} alt={label} className={className} />
        : <div className={`thumb thumb--empty ${className}`}><span className="small">L’aperçu apparaîtra ici</span></div>}
    </div>
  );
});
