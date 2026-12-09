import { EventEmitter } from "node:events";

/**
 * Bus d'événements « en direct » (patron Observer) : les routes publient, le tableau de bord admin écoute (SSE).
 * On garde les 50 derniers événements pour qu'un admin qui ouvre la page voie l'activité récente.
 */
export const liveBus = new EventEmitter();
liveBus.setMaxListeners(100);

const recent = [];
let counter = 0;

export function publish(type, data = {}) {
    const event = { id: ++counter, type, at: new Date().toISOString(), data };
    recent.push(event);
    if (recent.length > 50) recent.shift();
    liveBus.emit("event", event);
    return event;
}

export const recentEvents = () => [...recent];
