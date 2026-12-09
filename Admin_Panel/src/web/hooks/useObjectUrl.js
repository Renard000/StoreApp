import { useEffect, useMemo } from 'react';
import { isFile } from '../../domain/validators';

/**
 * Adresse affichable pour une image : l'URL telle quelle, ou une adresse temporaire (blob:)
 * pour un fichier choisi sur l'ordinateur.
 * Cycle de vie : l'adresse temporaire est libérée (revokeObjectURL) quand le fichier change
 * ou que le composant disparaît. Sans ça, chaque aperçu resterait en mémoire.
 */
export function useObjectUrl(value) {
  const objectUrl = useMemo(() => (isFile(value) ? URL.createObjectURL(value) : null), [value]);

  useEffect(() => () => {
    if (objectUrl) URL.revokeObjectURL(objectUrl);
  }, [objectUrl]);

  return objectUrl ?? (typeof value === 'string' ? value : '');
}
