import { useEffect, useState } from 'react';

/** Retourne la valeur seulement après `delay` ms sans changement (recherche, aperçu d'image…). */
export function useDebouncedValue(value, delay = 300) {
  const [debounced, setDebounced] = useState(value);

  useEffect(() => {
    const timer = setTimeout(() => setDebounced(value), delay);
    return () => clearTimeout(timer); // nettoyage : aucun minuteur ne survit au démontage
  }, [value, delay]);

  return debounced;
}
