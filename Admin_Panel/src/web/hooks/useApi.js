import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Charge des données avec une fonction asynchrone (services.admin.*).
 * - recharge quand `deps` change, annule la requête précédente (pas de réponse obsolète affichée) ;
 * - `reload()` pour rafraîchir après une action ; `setData` pour une mise à jour locale immédiate.
 */
export function useApi(load, deps = []) {
  const [state, setState] = useState({ data: null, loading: true, error: null });
  const loadRef = useRef(load);
  loadRef.current = load;
  const [version, setVersion] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    setState((s) => ({ ...s, loading: true, error: null }));
    loadRef.current({ signal: controller.signal })
      .then((data) => setState({ data, loading: false, error: null }))
      .catch((error) => {
        if (error.name === 'AbortError') return;
        setState((s) => ({ ...s, loading: false, error: error.message }));
      });
    return () => controller.abort();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [...deps, version]);

  const reload = useCallback(() => setVersion((v) => v + 1), []);
  const setData = useCallback((updater) => setState((s) => ({ ...s, data: typeof updater === 'function' ? updater(s.data) : updater })), []);
  return { ...state, reload, setData };
}
