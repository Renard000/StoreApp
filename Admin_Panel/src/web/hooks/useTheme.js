import { useCallback, useEffect, useState } from 'react';

const STORAGE_KEY = 'admin.theme';

function initialTheme() {
  // index.html a déjà appliqué le thème avant le premier affichage : on le relit.
  const current = document.documentElement.getAttribute('data-bs-theme');
  return current === 'dark' ? 'dark' : 'light';
}

/** Thème clair / sombre natif de Bootstrap 5.3 : un seul attribut, aucun CSS en plus. */
export function useTheme() {
  const [theme, setTheme] = useState(initialTheme);

  useEffect(() => {
    document.documentElement.setAttribute('data-bs-theme', theme);
    try {
      window.localStorage.setItem(STORAGE_KEY, theme);
    } catch {
      // Stockage indisponible : le thème vaut pour cette visite seulement.
    }
  }, [theme]);

  const toggleTheme = useCallback(() => setTheme((t) => (t === 'dark' ? 'light' : 'dark')), []);
  return [theme, toggleTheme];
}
