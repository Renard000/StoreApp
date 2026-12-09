import { useCallback, useMemo } from 'react';
import { useHistory, useLocation } from 'react-router-dom';

/**
 * Paramètres de l'URL comme état (page, recherche, filtre, fenêtre ouverte).
 * Avantages : l'état survit au rafraîchissement et le lien peut être partagé.
 */
export function useQueryParams() {
  const { pathname, search } = useLocation();
  const history = useHistory();

  const params = useMemo(() => Object.fromEntries(new URLSearchParams(search)), [search]);

  const setParams = useCallback((changes) => {
    const next = new URLSearchParams(search);
    Object.entries(changes).forEach(([key, value]) => {
      if (value === undefined || value === null || value === '') next.delete(key);
      else next.set(key, String(value));
    });
    const qs = next.toString();
    history.replace(`${pathname}${qs ? `?${qs}` : ''}`);
  }, [history, pathname, search]);

  return [params, setParams];
}
