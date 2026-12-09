import { ApiError } from '../../dal/ApiError';

/** Règles métier de la session administrateur. */
export class AuthService {
  #repository;
  #storage;

  constructor(repository, storage) {
    this.#repository = repository;
    this.#storage = storage;
  }

  async signIn(email, password) {
    const session = await this.#repository.signIn(email, password);
    if (session.user.role !== 'admin') {
      throw new ApiError("Ce compte n'a pas accès au panneau d'administration.", 403);
    }
    this.#storage.set(session);
    return session.user;
  }

  signOut() {
    this.#storage.clear();
  }

  /** Utilisateur de la session précédente, ou null si le jeton est absent ou expiré. */
  restoreUser() {
    const session = this.#storage.get();
    if (!session?.token || AuthService.#isExpired(session.token)) {
      this.#storage.clear();
      return null;
    }
    return session.user;
  }

  /** Lit la date d'expiration du JWT sans bibliothèque (la signature est vérifiée par le serveur). */
  static #isExpired(token) {
    try {
      const base64 = token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
      const { exp } = JSON.parse(window.atob(base64));
      return typeof exp === 'number' && exp * 1000 <= Date.now();
    } catch {
      return true;
    }
  }
}
