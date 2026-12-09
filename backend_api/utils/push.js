import { cert, getApps, initializeApp } from "firebase-admin/app";
import { getMessaging } from "firebase-admin/messaging";
import { readFileSync } from "node:fs";
import { User } from "../Models/User.js";

/**
 * Notifications push (Firebase Cloud Messaging).
 * .env : FIREBASE_SERVICE_ACCOUNT=./firebase-service-account.json  (clé privée : ne JAMAIS la publier)
 * Sans configuration, les notifications restent dans l'app (cloche) sans push.
 */
let messaging = null;
try {
    const path = process.env.FIREBASE_SERVICE_ACCOUNT;
    if (path) {
        const account = JSON.parse(readFileSync(path, "utf8"));
        if (!getApps().length) initializeApp({ credential: cert(account) });
        messaging = getMessaging();
        console.log("🔔 Firebase Cloud Messaging prêt.");
    }
} catch (e) {
    console.error("Firebase non initialisé :", e.message);
}

export const pushEnabled = () => messaging !== null;

/** Canal Android selon le type (réglable par l'utilisateur dans les paramètres du téléphone). */
const channelOf = (type) => (["order", "payout"].includes(type) ? "orders"
    : type === "refund" ? "refunds"
    : ["application", "welcome", "moderation", "account"].includes(type) ? "account"
    : type === "chat" ? "messages" : "general");

/** Envoie un push à tous les appareils d'un utilisateur ; supprime les jetons devenus invalides. */
export async function pushToUser(userId, { title, body = "", type = "general", data = {} }) {
    if (!messaging) return;
    const user = await User.findById(userId).select("+fcmTokens").lean();
    const tokens = user?.fcmTokens ?? [];
    if (!tokens.length) return;
    // data : uniquement des chaînes (exigence FCM).
    const payload = Object.fromEntries(Object.entries({ type, ...data }).map(([k, v]) => [k, Array.isArray(v) ? v.join(",") : String(v ?? "")]));
    try {
        const res = await messaging.sendEachForMulticast({
            tokens,
            notification: { title, body: body.slice(0, 240) },
            data: payload,
            android: { priority: "high", notification: { channelId: channelOf(type), color: "#6A5AF9", sound: "default" } },
        });
        const dead = res.responses
            .map((r, i) => (!r.success && ["messaging/registration-token-not-registered", "messaging/invalid-registration-token"].includes(r.error?.code) ? tokens[i] : null))
            .filter(Boolean);
        if (dead.length) await User.updateOne({ _id: userId }, { $pull: { fcmTokens: { $in: dead } } });
    } catch (e) {
        console.error("Push non envoyé :", e.message);
    }
}
