import { Notification } from "../Models/notification.js";
import { User } from "../Models/User.js";
import { publish } from "./live.js";
import { pushToUser } from "./push.js";

/** Crée une notification pour un utilisateur. Ne fait jamais échouer l'action principale. */
export async function notify(userId, { type, title, body = "", data = {} }) {
    try {
        const n = await Notification.create({ userId, type, title, body, data });
        // Temps réel : l'app (flux /api/me/live) et le panel admin la reçoivent instantanément.
        publish("notification", { userId: String(userId), notification: n.toObject() });
        // Aussi en notification push sur le téléphone (si Firebase est configuré).
        pushToUser(userId, { title, body, type, data: { notificationId: String(n._id), ...data } }).catch(() => {});
        return n;
    } catch (e) {
        console.error("Notification non envoyée :", e.message);
        return null;
    }
}

/** Notifie tous les administrateurs (dossier à examiner, litige…). */
export async function notifyAdmins(payload) {
    const admins = await User.find({ role: "admin" }).select("_id").lean();
    await Promise.all(admins.map((a) => notify(a._id, payload)));
}

/** Montant en cents → « 12,50 $ » pour les messages. */
export const money = (cents) =>
    new Intl.NumberFormat("fr-CA", { style: "currency", currency: "CAD" }).format((cents ?? 0) / 100);
