import { publish } from "../utils/live.js";
import { sendVerificationCode } from "./verification.js";
import express from "express";
import rateLimit from "express-rate-limit";
import bcrypt from "bcryptjs";
import jwt from "jsonwebtoken";
import { User, PASSWORD_REGEX } from "../Models/User.js";
import { handleError, serverError } from "../utils/http.js";

export const authRouter = express.Router();

const JWT_SECRET = process.env.JWT_SECRET;
if (!JWT_SECRET) throw new Error("JWT_SECRET manquant dans le fichier .env");

const BCRYPT_ROUNDS = 10;
const TOKEN_LIFETIME = "7d";

/** Retire le mot de passe avant d'envoyer un utilisateur au client. */
function toPublicUser(userDoc) {
    const { password: _password, ...user } = userDoc.toObject();
    return user;
}

// Maximum 10 tentatives de connexion par IP toutes les 15 minutes (anti force brute).
const signinLimiter = rateLimit({
    windowMs: 15 * 60 * 1000,
    limit: 10,
    standardHeaders: true,
    legacyHeaders: false,
    message: { msg: "Trop de tentatives. Réessayez dans 15 minutes." },
});

// Inscription : crée le compte SANS ouvrir de session.
authRouter.post("/api/signup", async (req, res) => {
    try {
        const { fullName, email, password } = req.body;

        // Le mot de passe en clair n'existe qu'ici : c'est le seul endroit où on peut le valider.
        if (typeof password !== "string" || !PASSWORD_REGEX.test(password)) {
            return res.status(400).json({
                msg: "Le mot de passe doit contenir au moins 8 caractères, une majuscule, une minuscule, un chiffre et un symbole.",
            });
        }

        const hashedPassword = await bcrypt.hash(password, BCRYPT_ROUNDS);
        // role n'est pas lu depuis req.body : tout nouveau compte est "buyer".
        const user = await new User({ fullName, email, password: hashedPassword }).save();

        // Code de vérification envoyé par e-mail (en arrière-plan : l'inscription ne dépend pas du serveur de mail).
        sendVerificationCode(user._id).catch((err) => console.error("Code non envoyé :", err.message));
        publish("user_registered", { userId: String(user._id), fullName: user.fullName, email: user.email });
        return res.status(201).json({ user: toPublicUser(user) });
    } catch (e) {
        return handleError(res, e, "Un compte existe déjà avec ce courriel.");
    }
});

// Connexion : seule route qui délivre un jeton JWT.
authRouter.post("/api/signin", signinLimiter, async (req, res) => {
    try {
        // typeof : bloque l'injection NoSQL du type { "email": { "$gt": "" } }.
        const email = typeof req.body.email === "string" ? req.body.email.trim().toLowerCase() : "";
        const password = typeof req.body.password === "string" ? req.body.password : "";

        const user = await User.findOne({ email });
        const isMatch = user !== null && (await bcrypt.compare(password, user.password));

        if (!isMatch) {
            return res.status(401).json({ msg: "Courriel ou mot de passe incorrect." });
        }

        const token = jwt.sign({ id: user._id }, JWT_SECRET, { expiresIn: TOKEN_LIFETIME });
        // Compte suspendu / fermé par l'admin : connexion refusée avec la raison.
        if (user.status === "deleted") return res.status(401).json({ msg: "Courriel ou mot de passe incorrect." });
        if (user.status === "suspended" || user.status === "banned") {
            return res.status(403).json({
                msg: user.status === "banned" ? "Ce compte a été fermé par l'administrateur."
                    : `Compte suspendu${user.statusReason ? ` : ${user.statusReason}` : "."}`,
            });
        }
        return res.json({ token, user: toPublicUser(user) });
    } catch (e) {
        return serverError(res, e);
    }
});
