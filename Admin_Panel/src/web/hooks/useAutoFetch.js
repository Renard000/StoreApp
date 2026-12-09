import { useEffect } from 'react';
import { useDispatch } from 'react-redux';

/**
 * Lance un thunk au montage et à chaque changement de paramètres.
 * Avec abortOnChange, la requête précédente est annulée (paramètres changés ou composant démonté) :
 * pas de réponse inutile à traiter, pas de mémoire gaspillée.
 */
export function useAutoFetch(thunk, arg, { enabled = true, abortOnChange = false } = {}) {
  const dispatch = useDispatch();
  const key = JSON.stringify(arg ?? null);

  useEffect(() => {
    if (!enabled) return undefined;
    const request = dispatch(thunk(arg));
    return abortOnChange ? () => request.abort() : undefined;
    // `key` représente `arg` : on évite de relancer si l'objet change mais pas son contenu.
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [dispatch, thunk, key, enabled, abortOnChange]);
}
