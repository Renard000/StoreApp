import { Activity } from "../Models/activity.js";

/** Enregistre une action (sans jamais bloquer ni faire échouer la requête). */
export function track(userId, type, extra = {}) {
    if (!userId) return;
    Activity.create({ userId, type, ...extra }).catch((e) => console.error("Activité non enregistrée :", e.message));
}
