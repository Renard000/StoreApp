import { ApiError } from './ApiError';

/**
 * Client HTTP unique de l'application (fetch natif : aucune bibliothèque en plus).
 * - ajoute le jeton JWT automatiquement ;
 * - coupe les requêtes trop longues (délai maximal) ;
 * - accepte un AbortSignal pour annuler une requête devenue inutile ;
 * - transforme toute erreur en ApiError.
 * Il ne connaît ni Redux ni React : il reçoit ce dont il a besoin par le constructeur (inversion des dépendances).
 */
export class HttpClient {
  #baseUrl;
  #getToken;
  #onUnauthorized;
  #timeoutMs;

  constructor({ baseUrl = '', getToken = () => null, onUnauthorized = () => {}, timeoutMs = 15000 } = {}) {
    this.#baseUrl = baseUrl.replace(/\/$/, '');
    this.#getToken = getToken;
    this.#onUnauthorized = onUnauthorized;
    this.#timeoutMs = timeoutMs;
  }

  get(path, options) {
    return this.#request('GET', path, options);
  }

  post(path, body, options) {
    return this.#request('POST', path, { ...options, body });
  }

  patch(path, body, options) {
    return this.#request('PATCH', path, { ...options, body });
  }

  delete(path, options) {
    return this.#request('DELETE', path, options);
  }

  async #request(method, path, { body, query, signal, timeoutMs = this.#timeoutMs } = {}) {
    const token = this.#getToken();
    // FormData (envoi de fichier) : le navigateur écrit lui-même l'en-tête multipart avec sa « boundary ».
    const isForm = typeof FormData !== 'undefined' && body instanceof FormData;
    const headers = { Accept: 'application/json' };
    if (body !== undefined && !isForm) headers['Content-Type'] = 'application/json';
    if (token) headers.Authorization = `Bearer ${token}`;

    // Un contrôleur interne réunit deux raisons d'annuler : le délai maximal et l'appelant.
    const controller = new AbortController();
    let timedOut = false;
    const timer = setTimeout(() => {
      timedOut = true;
      controller.abort();
    }, timeoutMs);
    const forwardAbort = () => controller.abort();
    if (signal?.aborted) controller.abort();
    else signal?.addEventListener('abort', forwardAbort, { once: true });

    try {
      const response = await fetch(this.#buildUrl(path, query), {
        method,
        headers,
        body: body === undefined || isForm ? body : JSON.stringify(body),
        signal: controller.signal,
      });
      const data = response.status === 204 ? null : await response.json().catch(() => null);

      if (!response.ok) {
        // 401 avec un jeton = jeton expiré ou révoqué. Sans jeton (connexion ratée), ce n'est pas une expiration.
        if (response.status === 401 && token) this.#onUnauthorized();
        throw new ApiError(data?.msg ?? `Erreur inattendue (${response.status}).`, response.status);
      }
      return data;
    } catch (error) {
      if (error instanceof ApiError) throw error;
      if (error.name === 'AbortError') {
        if (timedOut) throw new ApiError('Le serveur met trop de temps à répondre.', 0, error);
        throw error; // annulée volontairement (ex. page quittée) : ce n'est pas une panne
      }
      throw new ApiError('Impossible de joindre le serveur. Vérifiez votre connexion.', 0, error);
    } finally {
      clearTimeout(timer);
      signal?.removeEventListener('abort', forwardAbort);
    }
  }

  #buildUrl(path, query) {
    if (!query) return `${this.#baseUrl}${path}`;
    const params = new URLSearchParams();
    Object.entries(query).forEach(([key, value]) => {
      if (value !== undefined && value !== null && value !== '') params.set(key, String(value));
    });
    const qs = params.toString();
    return `${this.#baseUrl}${path}${qs ? `?${qs}` : ''}`;
  }
}
