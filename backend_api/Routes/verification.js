import crypto from "node:crypto";
import express from "express";
import rateLimit from "express-rate-limit";
import bcrypt from "bcryptjs";
import jwt from "jsonwebtoken";
import { OAuth2Client } from "google-auth-library";
import { User } from "../Models/User.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, serverError } from "../utils/http.js";
import { publish } from "../utils/live.js";
import { sendMail, verificationEmail } from "../utils/mailer.js";

export const verificationRouter = express.Router();

const CODE_TTL_MS = 15 * 60 * 1000;
const RESEND_DELAY_MS = 60 * 1000;
const MAX_ATTEMPTS = 5;
const hashCode = (code) => crypto.createHash("sha256").update(code).digest("hex");

const limiter = rateLimit({ windowMs: 15 * 60 * 1000, limit: 20, standardHeaders: true, legacyHeaders: false, message: { msg: "Trop de tentatives. Réessayez plus tard." } });

/** Génère un nouveau code (crypto : imprévisible), le stocke haché et l'envoie par e-mail. */
export async function sendVerificationCode(userId) {
    const user = await User.findById(userId).select("+emailCodeSentAt");
    if (!user || user.emailVerified) return { already: true };
    if (user.emailCodeSentAt && Date.now() - user.emailCodeSentAt.getTime() < RESEND_DELAY_MS) {
        return { waitSeconds: Math.ceil((RESEND_DELAY_MS - (Date.now() - user.emailCodeSentAt.getTime())) / 1000) };
    }
    const code = String(crypto.randomInt(0, 1_000_000)).padStart(6, "0");
    user.emailCodeHash = hashCode(code);
    user.emailCodeExpires = new Date(Date.now() + CODE_TTL_MS);
    user.emailCodeAttempts = 0;
    user.emailCodeSentAt = new Date();
    await user.save();
    await sendMail({ to: user.email, ...verificationEmail(user.fullName, code) });
    return { sent: true };
}

// Renvoyer un code (1 par minute).
verificationRouter.post("/api/auth/email/send", requireAuth, limiter, async (req, res) => {
    try {
        const r = await sendVerificationCode(req.user._id);
        if (r.already) return res.json({ verified: true });
        if (r.waitSeconds) return res.status(429).json({ msg: `Patientez ${r.waitSeconds} s avant de redemander un code.`, waitSeconds: r.waitSeconds });
        return res.json({ sent: true, resendIn: RESEND_DELAY_MS / 1000 });
    } catch (e) {
        return serverError(res, e);
    }
});

// Vérifier le code. 5 essais maximum par code (contre la devinette).
verificationRouter.post("/api/auth/email/verify", requireAuth, limiter, async (req, res) => {
    try {
        const code = typeof req.body.code === "string" ? req.body.code.replace(/\D/g, "") : "";
        const user = await User.findById(req.user._id).select("+emailCodeHash +emailCodeExpires +emailCodeAttempts");
        if (user.emailVerified) return res.json({ verified: true });
        if (!user.emailCodeHash || !user.emailCodeExpires || user.emailCodeExpires < new Date()) {
            return res.status(400).json({ msg: "Code expiré. Demandez-en un nouveau.", code: "CODE_EXPIRED" });
        }
        if (user.emailCodeAttempts >= MAX_ATTEMPTS) {
            return res.status(429).json({ msg: "Trop d'essais. Demandez un nouveau code.", code: "TOO_MANY_ATTEMPTS" });
        }
        const ok = code.length === 6 && crypto.timingSafeEqual(Buffer.from(hashCode(code)), Buffer.from(user.emailCodeHash));
        if (!ok) {
            user.emailCodeAttempts += 1;
            await user.save();
            const left = MAX_ATTEMPTS - user.emailCodeAttempts;
            return res.status(400).json({ msg: left > 0 ? `Code incorrect. Encore ${left} essai(s).` : "Trop d'essais. Demandez un nouveau code.", attemptsLeft: left });
        }
        user.emailVerified = true;
        user.emailCodeHash = "";
        user.emailCodeExpires = null;
        await user.save();
        return res.json({ verified: true });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// Connexion / inscription avec Google
// =====================================================================
const googleClient = new OAuth2Client();
const JWT_SECRET = process.env.JWT_SECRET;

/**
 * L'app envoie le « jeton d'identité » obtenu de Google. Le serveur vérifie sa signature et son destinataire
 * (GOOGLE_WEB_CLIENT_ID), puis connecte le compte existant ou en crée un — déjà vérifié par Google.
 */
verificationRouter.post("/api/auth/google", limiter, async (req, res) => {
    try {
        const idToken = typeof req.body.idToken === "string" ? req.body.idToken : "";
        if (!process.env.GOOGLE_WEB_CLIENT_ID) return res.status(503).json({ msg: "Connexion Google non configurée sur le serveur." });
        let payload;
        try {
            const ticket = await googleClient.verifyIdToken({ idToken, audience: process.env.GOOGLE_WEB_CLIENT_ID });
            payload = ticket.getPayload();
        } catch {
            return res.status(401).json({ msg: "Connexion Google refusée. Réessayez." });
        }
        if (!payload?.email || !payload.email_verified) return res.status(401).json({ msg: "Adresse Google non vérifiée." });

        const email = payload.email.toLowerCase();
        let user = await User.findOne({ $or: [{ googleId: payload.sub }, { email }] });
        let created = false;
        if (!user) {
            // Mot de passe aléatoire (jamais communiqué) : le compte se connecte avec Google.
            const password = await bcrypt.hash(crypto.randomBytes(32).toString("hex"), 10);
            user = await new User({
                fullName: payload.name || email.split("@")[0], email, password,
                googleId: payload.sub, avatarUrl: payload.picture ?? "", authProvider: "google", emailVerified: true,
            }).save();
            created = true;
            publish("user_registered", { userId: String(user._id), fullName: user.fullName, email: user.email, via: "google" });
        } else {
            // Compte existant avec le même e-mail : on le relie à Google (Google a prouvé la propriété de l'adresse).
            if (!user.googleId) user.googleId = payload.sub;
            if (!user.avatarUrl && payload.picture) user.avatarUrl = payload.picture;
            user.emailVerified = true;
            await user.save();
        }
        if (user.status === "suspended" || user.status === "banned") {
            return res.status(403).json({ msg: user.status === "banned" ? "Ce compte a été fermé par l'administrateur." : `Compte suspendu${user.statusReason ? ` : ${user.statusReason}` : "."}` });
        }
        const token = jwt.sign({ id: user._id }, JWT_SECRET, { expiresIn: "7d" });
        const { password: _p, ...publicUser } = user.toObject();
        return res.status(created ? 201 : 200).json({ token, user: publicUser, created });
    } catch (e) {
        return handleError(res, e);
    }
});

// =====================================================================
// Appareils (notifications push)
// =====================================================================
const validToken = (t) => typeof t === "string" && t.length > 20 && t.length < 4096;

verificationRouter.post("/api/me/devices", requireAuth, async (req, res) => {
    try {
        if (!validToken(req.body.token)) return res.status(400).json({ msg: "Jeton invalide." });
        // Un téléphone n'appartient qu'à un compte : retiré des autres comptes, puis ajouté (10 appareils max).
        await User.updateMany({ _id: { $ne: req.user._id }, fcmTokens: req.body.token }, { $pull: { fcmTokens: req.body.token } });
        await User.updateOne({ _id: req.user._id }, { $addToSet: { fcmTokens: req.body.token } });
        await User.updateOne({ _id: req.user._id }, { $push: { fcmTokens: { $each: [], $slice: -10 } } });
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});

verificationRouter.post("/api/me/devices/remove", requireAuth, async (req, res) => {
    try {
        if (validToken(req.body.token)) await User.updateOne({ _id: req.user._id }, { $pull: { fcmTokens: req.body.token } });
        return res.status(204).end();
    } catch (e) {
        return serverError(res, e);
    }
});
