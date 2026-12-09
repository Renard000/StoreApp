import express from "express";
import { OPEN_STATUSES, VendorApplication } from "../Models/vendorApplication.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, notFound, serverError } from "../utils/http.js";
import { publish } from "../utils/live.js";
import { notify, notifyAdmins } from "../utils/notify.js";

export const applicationsRouter = express.Router();

const text = (v, max) => (typeof v === "string" ? v.trim().slice(0, max) : "");
const isRef = (v) => typeof v === "string" && (/^\/uploads\/[\w.-]+$/.test(v) || /^https:\/\//.test(v));

/** Ce que l'utilisateur peut remplir (le statut et l'historique ne sont JAMAIS lus depuis la requête). */
function readForm(body) {
    const a = body.address ?? {};
    const d = body.documents ?? {};
    return {
        storeName: text(body.storeName, 60),
        description: text(body.description, 500),
        businessType: body.businessType === "company" ? "company" : "individual",
        legalName: text(body.legalName, 120),
        businessNumber: text(body.businessNumber, 40),
        phone: text(body.phone, 30),
        address: { line1: text(a.line1, 120), city: text(a.city, 60), state: text(a.state, 60), postalCode: text(a.postalCode, 12), country: text(a.country, 60) || "Canada" },
        categories: Array.isArray(body.categories) ? body.categories.filter((c) => typeof c === "string").slice(0, 10) : [],
        documents: {
            identity: isRef(d.identity) ? d.identity : "",
            proofOfAddress: isRef(d.proofOfAddress) ? d.proofOfAddress : "",
            businessRegistration: isRef(d.businessRegistration) ? d.businessRegistration : "",
        },
        acceptTerms: body.acceptTerms === true,
    };
}

/** Pièces manquantes, en clair (vérifiées aussi par l'admin). */
export function missingFields(app) {
    const m = [];
    if ((app.storeName ?? "").length < 2) m.push("Nom de la boutique");
    if ((app.description ?? "").length < 20) m.push("Présentation de la boutique (20 caractères minimum)");
    if ((app.legalName ?? "").length < 2) m.push("Nom légal");
    if ((app.phone ?? "").replace(/\D/g, "").length < 10) m.push("Téléphone");
    if (!app.address?.line1 || !app.address?.city || !app.address?.postalCode) m.push("Adresse complète");
    if (!app.documents?.identity) m.push("Pièce d'identité");
    if (!app.documents?.proofOfAddress) m.push("Justificatif de domicile");
    if (app.businessType === "company" && !app.businessNumber) m.push("Numéro d'entreprise");
    if (app.businessType === "company" && !app.documents?.businessRegistration) m.push("Certificat d'immatriculation");
    if (!app.categories?.length) m.push("Catégories de produits");
    if (!app.acceptTerms) m.push("Acceptation des conditions vendeur");
    return m;
}

// Mon dossier (le plus récent).
applicationsRouter.get("/api/vendor-applications/me", requireAuth, async (req, res) => {
    try {
        const app = await VendorApplication.findOne({ userId: req.user._id }).sort({ createdAt: -1 }).lean();
        // Enveloppe { application } : « aucun dossier » = application null (plus simple à lire côté app).
        return res.json({ application: app ? { ...app, missingNow: missingFields(app) } : null });
    } catch (e) {
        return serverError(res, e);
    }
});

// Déposer un dossier.
applicationsRouter.post("/api/vendor-applications", requireAuth, async (req, res) => {
    try {
        if (req.user.role !== "buyer") return res.status(400).json({ msg: "Votre compte est déjà vendeur." });
        const existing = await VendorApplication.findOne({ userId: req.user._id, status: { $in: OPEN_STATUSES } });
        if (existing) return res.status(409).json({ msg: "Vous avez déjà un dossier en cours." });

        const form = readForm(req.body);
        const missing = missingFields(form);
        if (missing.length) return res.status(400).json({ msg: `Dossier incomplet : ${missing.join(", ")}.`, missing });

        const app = await VendorApplication.create({
            ...form, userId: req.user._id, status: "submitted",
            history: [{ status: "submitted", by: "user", note: "Dossier déposé." }],
        });
        await notify(req.user._id, {
            type: "application", title: "Dossier reçu 📄",
            body: "Merci ! Votre demande pour devenir vendeur est enregistrée. Vous serez notifié à chaque étape.",
            data: { applicationId: String(app._id) },
        });
        await notifyAdmins({ type: "application", title: "Nouveau dossier vendeur", body: `${form.storeName} — ${req.user.fullName}`, data: { applicationId: String(app._id) } });
        publish("application_submitted", { applicationId: String(app._id), storeName: form.storeName, userId: String(req.user._id) });
        return res.status(201).json(app);
    } catch (e) {
        return handleError(res, e);
    }
});

// Compléter un dossier quand l'admin demande des informations (needs_info) → retour en examen.
applicationsRouter.patch("/api/vendor-applications/me", requireAuth, async (req, res) => {
    try {
        const app = await VendorApplication.findOne({ userId: req.user._id, status: { $in: ["needs_info", "submitted"] } }).sort({ createdAt: -1 });
        if (!app) return notFound(res, "Aucun dossier modifiable.");
        const form = readForm(req.body);
        const missing = missingFields(form);
        if (missing.length) return res.status(400).json({ msg: `Dossier incomplet : ${missing.join(", ")}.`, missing });
        Object.assign(app, form);
        const wasNeedsInfo = app.status === "needs_info";
        app.status = "submitted";
        app.missing = [];
        app.history.push({ status: "submitted", by: "user", note: wasNeedsInfo ? "Dossier complété par le demandeur." : "Dossier modifié." });
        await app.save();
        if (wasNeedsInfo) {
            await notify(req.user._id, { type: "application", title: "Compléments reçus", body: "Votre dossier repart en examen.", data: { applicationId: String(app._id) } });
            await notifyAdmins({ type: "application", title: "Dossier complété", body: app.storeName, data: { applicationId: String(app._id) } });
        }
        return res.json(app);
    } catch (e) {
        return handleError(res, e);
    }
});

// Retirer sa demande.
applicationsRouter.post("/api/vendor-applications/me/withdraw", requireAuth, async (req, res) => {
    try {
        const app = await VendorApplication.findOne({ userId: req.user._id, status: { $in: OPEN_STATUSES } }).sort({ createdAt: -1 });
        if (!app) return notFound(res, "Aucun dossier en cours.");
        app.status = "withdrawn";
        app.history.push({ status: "withdrawn", by: "user", note: "Demande retirée." });
        await app.save();
        return res.json(app);
    } catch (e) {
        return serverError(res, e);
    }
});
