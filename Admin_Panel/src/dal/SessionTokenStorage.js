/**
 * Garde la session (jeton + utilisateur) dans sessionStorage : effacée à la fermeture de l'onglet,
 * plus sûr que localStorage pour un compte administrateur.
 * La valeur est aussi gardée en mémoire : pas de lecture disque à chaque requête.
 */
export class SessionTokenStorage {
  #key;
  #cache;

  constructor(key = 'admin.session') {
    this.#key = key;
    this.#cache = this.#read();
  }

  get() {
    return this.#cache;
  }

  set(session) {
    this.#cache = session;
    try {
      window.sessionStorage.setItem(this.#key, JSON.stringify(session));
    } catch {
      // Stockage indisponible (navigation privée stricte) : la session reste en mémoire.
    }
  }

  clear() {
    this.#cache = null;
    try {
      window.sessionStorage.removeItem(this.#key);
    } catch {
      // Rien à faire.
    }
  }

  #read() {
    try {
      const raw = window.sessionStorage.getItem(this.#key);
      return raw ? JSON.parse(raw) : null;
    } catch {
      return null;
    }
  }
}
