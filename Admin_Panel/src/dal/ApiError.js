/** Erreur unique pour tout ce qui vient du réseau : l'interface n'a qu'un seul cas à gérer. */
export class ApiError extends Error {
  constructor(message, status = 0, cause = undefined) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.cause = cause;
  }

  get isNetworkError() {
    return this.status === 0;
  }
}
