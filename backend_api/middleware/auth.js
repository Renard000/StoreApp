import jwt from "jsonwebtoken";
import { User } from "../Models/User.js";

const JWT_SECRET = process.env.JWT_SECRET;

/** Lit le jeton : en-tête "Authorization: Bearer …", ou ?access_token=… (flux temps réel : EventSource n'envoie pas d'en-tête). */
function readToken(req, allowQuery) {
    const [scheme, token] = (req.headers.authorization ?? "").split(" ");
    if (scheme === "Bearer" && token) return token;
    if (allowQuery && typeof req.query.access_token === "string") return req.query.access_token;
    return null;
}

async function loadUser(token) {
    const { id } = jwt.verify(token, JWT_SECRET);
    const user = await User.findById(id).select("-password").lean();
    if (user) {
        // « Vu pour la dernière fois », mis à jour au plus une fois par minute (pas d'écriture à chaque requête).
        const last = user.lastSeenAt ? new Date(user.lastSeenAt).getTime() : 0;
        if (Date.now() - last > 60_000) User.updateOne({ _id: user._id }, { $set: { lastSeenAt: new Date() } }).catch(() => {});
    }
    return user;
}

function blocked(user) {
    if (user.status === "suspended") return `Compte suspendu${user.statusReason ? ` : ${user.statusReason}` : "."} Contactez le support.`;
    if (user.status === "banned") return "Ce compte a été fermé par l'administrateur.";
    if (user.status === "deleted") return "Ce compte a été supprimé.";
    return null;
}

/**
 * Vérifie le jeton et place l'utilisateur dans req.user.
 * Un compte suspendu ou banni par l'admin est refusé partout.
 */
export function requireAuth(req, res, next) { return authenticate(req, res, next, false); }

/** Variante pour le flux temps réel (SSE) : accepte ?access_token=. */
export function requireAuthStream(req, res, next) { return authenticate(req, res, next, true); }

async function authenticate(req, res, next, allowQuery) {
    const token = readToken(req, allowQuery);
    if (!token) return res.status(401).json({ msg: "Authentification requise." });
    try {
        const user = await loadUser(token);
        if (!user) return res.status(401).json({ msg: "Session invalide. Reconnectez-vous." });
        const reason = blocked(user);
        if (reason) return res.status(403).json({ msg: reason, code: "ACCOUNT_BLOCKED" });
        req.user = user;
        return next();
    } catch {
        return res.status(401).json({ msg: "Session expirée. Reconnectez-vous." });
    }
}

/** Connexion facultative : req.user est rempli si un jeton valide est présent (routes publiques personnalisées). */
export async function optionalAuth(req, _res, next) {
    const token = readToken(req, false);
    if (token) {
        try {
            const user = await loadUser(token);
            if (user && !blocked(user)) req.user = user;
        } catch { /* jeton invalide : on continue en visiteur */ }
    }
    return next();
}

/** Autorise seulement certains rôles. Toujours placé APRÈS requireAuth. */
export const requireRole = (...roles) => (req, res, next) =>
    roles.includes(req.user?.role)
        ? next()
        : res.status(403).json({ msg: "Accès refusé." });
