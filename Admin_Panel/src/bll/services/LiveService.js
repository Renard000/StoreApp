import { AppEvents } from '../EventBus';

/**
 * Flux « en direct » du serveur (Server-Sent Events).
 * Patron Observateur : chaque événement reçu est republié sur l'EventBus ; les pages s'y abonnent.
 * Reconnexion automatique (avec délai croissant) si le réseau ou le serveur coupe.
 */
export class LiveService {
  #events;
  #baseUrl;
  #getToken;
  #source = null;
  #retry = 1000;
  #timer = null;
  #status = 'off';

  constructor(events, { baseUrl = '', getToken }) {
    this.#events = events;
    this.#baseUrl = baseUrl.replace(/\/$/, '');
    this.#getToken = getToken;
  }

  get status() { return this.#status; }

  start() {
    if (this.#source) return;
    const token = this.#getToken();
    if (!token) return;
    const source = new EventSource(`${this.#baseUrl}/api/admin/live?access_token=${encodeURIComponent(token)}`);
    this.#source = source;
    this.#setStatus('connecting');
    source.onopen = () => { this.#retry = 1000; this.#setStatus('online'); };
    source.onerror = () => {
      source.close();
      this.#source = null;
      this.#setStatus('offline');
      this.#timer = setTimeout(() => this.start(), this.#retry);
      this.#retry = Math.min(this.#retry * 2, 30000);
    };
    // Tous les types d'événements envoyés par le serveur.
    ['order_paid', 'user_registered', 'application_submitted', 'application_approved', 'application_rejected',
      'application_needs_info', 'application_under_review', 'refund_requested', 'refund_escalated', 'refund_completed',
      'product_submitted', 'notification', 'map_updated', 'deletion_requested', 'deletion_cancelled', 'account_deleted'].forEach((type) => {
      source.addEventListener(type, (e) => {
        try { this.#events.emit(AppEvents.LIVE, JSON.parse(e.data)); } catch { /* message illisible ignoré */ }
      });
    });
  }

  stop() {
    clearTimeout(this.#timer);
    this.#source?.close();
    this.#source = null;
    this.#setStatus('off');
  }

  subscribe(listener) { return this.#events.on(AppEvents.LIVE, listener); }
  onStatus(listener) { return this.#events.on(AppEvents.LIVE_STATUS, listener); }

  #setStatus(status) {
    this.#status = status;
    this.#events.emit(AppEvents.LIVE_STATUS, status);
  }
}
