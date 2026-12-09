import { AppEvents } from '../EventBus';

/** Publie des notifications ; le composant <Toaster /> s'y abonne (Observateur). */
export class NotificationService {
  #events;
  #nextId = 0;

  constructor(events) {
    this.#events = events;
  }

  success(message) {
    this.#notify('success', message);
  }

  error(message) {
    this.#notify('danger', message);
  }

  subscribe(listener) {
    return this.#events.on(AppEvents.NOTIFY, listener);
  }

  #notify(variant, message) {
    this.#nextId += 1;
    this.#events.emit(AppEvents.NOTIFY, { id: this.#nextId, variant, message });
  }
}
