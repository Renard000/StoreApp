/**
 * Patron Observateur : des émetteurs publient des événements,
 * des abonnés réagissent, sans se connaître les uns les autres.
 */
export class EventBus {
  #listeners = new Map();

  /** Abonne une fonction. Retourne la fonction de désabonnement (à appeler au démontage). */
  on(event, listener) {
    if (!this.#listeners.has(event)) this.#listeners.set(event, new Set());
    this.#listeners.get(event).add(listener);
    return () => this.off(event, listener);
  }

  off(event, listener) {
    const set = this.#listeners.get(event);
    if (!set) return;
    set.delete(listener);
    if (set.size === 0) this.#listeners.delete(event); // libère la mémoire
  }

  emit(event, payload) {
    const set = this.#listeners.get(event);
    if (!set) return;
    // Copie : un abonné peut se désabonner pendant la diffusion sans casser la boucle.
    [...set].forEach((listener) => {
      try {
        listener(payload);
      } catch (error) {
        console.error(`Erreur dans un abonné de « ${event} » :`, error);
      }
    });
  }
}

export const AppEvents = Object.freeze({
  NOTIFY: 'app:notify',
  SESSION_EXPIRED: 'auth:session-expired',
  LIVE: 'live:event',
  LIVE_STATUS: 'live:status',
});
