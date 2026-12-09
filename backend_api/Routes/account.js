import crypto from "node:crypto";
import express from "express";
import bcrypt from "bcryptjs";
import { Activity } from "../Models/activity.js";
import { Conversation, Message } from "../Models/conversation.js";
import { DeletionRequest } from "../Models/deletionRequest.js";
import { Notification } from "../Models/notification.js";
import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { Refund } from "../Models/refund.js";
import { User } from "../Models/User.js";
import { VendorApplication } from "../Models/vendorApplication.js";
import { requireAuth, requireAuthStream, requireRole } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { liveBus, publish } from "../utils/live.js";
import { sendMail } from "../utils/mailer.js";
import { notify, notifyAdmins } from "../utils/notify.js";

export const accountRouter = express.Router();
const text = (v, max = 1000) => (typeof v === "string" ? v.trim().slice(0, max) : "");

// =====================================================================
// TEMPS RÉEL pour l'app : chaque notification de l'utilisateur arrive à la seconde (Server-Sent Events).
// =====================================================================
accountRouter.get("/api/me/live", requireAuthStream, async (req, res) => {
    res.set({ "Content-Type": "text/event-stream", "Cache-Control": "no-cache", Connection: "keep-alive", "X-Accel-Buffering": "no" });
    res.flushHeaders();
    const me = String(req.user._id);
    const unread = await Notification.countDocuments({ userId: req.user._id, read: false });
    res.write(`event: unread\ndata: ${JSON.stringify({ count: unread })}\n\n`);
    const send = (event) => {
        if (event.type === "notification" && event.data.userId === me) {
            res.write(`event: notification\ndata: ${JSON.stringify(event.data.notification)}\n\n`);
        }
        if (event.type === "account_deleted" && event.data.userId === me) {
            res.write(`event: account_deleted\ndata: {}\n\n`);
        }
    };
    liveBus.on("event", send);
    const heartbeat = setInterval(() => res.write(": ping\n\n"), 25_000);
    req.on("close", () => { clearInterval(heartbeat); liveBus.off("event", send); });
});

// =====================================================================
// SUPPRESSION DU COMPTE — côté utilisateur
// =====================================================================

/** Ce qui empêche une suppression immédiate (commandes en cours, litiges…), affiché à l'utilisateur et à l'admin. */
export async function deletionBlockers(userId) {
    const [openOrdersAsVendor, openRefunds, pendingOrders] = await Promise.all([
        Order.countDocuments({ status: "paid", items: { $elemMatch: { vendorId: userId, fulfillment: { $ne: "delivered" }, refundedQuantity: { $lt: 1 } } } }),
        Refund.countDocuments({ $or: [{ buyerId: userId }, { vendorId: userId }], status: { $in: ["requested", "rejected_by_vendor", "escalated", "failed"] } }),
        Order.countDocuments({ buyerId: userId, status: "paid", "items.fulfillment": { $in: ["processing", "shipped"] } }),
    ]);
    const list = [];
    if (openOrdersAsVendor) list.push(`${openOrdersAsVendor} commande(s) client à livrer`);
    if (pendingOrders) list.push(`${pendingOrders} commande(s) pas encore livrée(s)`);
    if (openRefunds) list.push(`${openRefunds} remboursement(s) en cours`);
    return list;
}

accountRouter.get("/api/me/deletion", requireAuth, async (req, res) => {
    try {
        const request = await DeletionRequest.findOne({ userId: req.user._id }).sort({ createdAt: -1 }).lean();
        return res.json({ request, blockers: await deletionBlockers(req.user._id), provider: req.user.authProvider ?? "password" });
    } catch (e) {
        return serverError(res, e);
    }
});

/**
 * Demander la suppression. Confirmation obligatoire : mot de passe (compte classique) ou le mot SUPPRIMER (compte Google).
 */
accountRouter.post("/api/me/deletion", requireAuth, async (req, res) => {
    try {
        if (req.user.role === "admin") return res.status(400).json({ msg: "Un administrateur ne peut pas supprimer son propre compte depuis l'app." });
        const user = await User.findById(req.user._id);
        if (user.authProvider === "google") {
            if (text(req.body.confirmation, 20).toUpperCase() !== "SUPPRIMER") return res.status(400).json({ msg: "Tapez SUPPRIMER pour confirmer." });
        } else if (!(await bcrypt.compare(typeof req.body.password === "string" ? req.body.password : "", user.password))) {
            return res.status(400).json({ msg: "Mot de passe incorrect." });
        }
        if (await DeletionRequest.exists({ userId: user._id, status: "pending" })) return res.status(409).json({ msg: "Une demande est déjà en cours." });

        const request = await DeletionRequest.create({
            userId: user._id, email: user.email, fullName: user.fullName, reason: text(req.body.reason),
            history: [{ status: "pending", by: "user", note: text(req.body.reason) || "Demande envoyée." }],
        });
        const blockers = await deletionBlockers(user._id);
        await notify(user._id, { type: "account", title: "Demande de suppression reçue", body: "Votre compte et vos données personnelles seront supprimés sous 30 jours au plus. Vous pouvez annuler la demande d'ici là.", data: { deletionId: String(request._id) } });
        await notifyAdmins({ type: "deletion", title: "Demande de suppression de compte", body: `${user.fullName} (${user.email})${blockers.length ? ` — ${blockers.join(", ")}` : ""}`, data: { deletionId: String(request._id) } });
        publish("deletion_requested", { deletionId: String(request._id), fullName: user.fullName, email: user.email });
        return res.status(201).json({ request, blockers });
    } catch (e) {
        return handleError(res, e);
    }
});

accountRouter.post("/api/me/deletion/cancel", requireAuth, async (req, res) => {
    try {
        const request = await DeletionRequest.findOne({ userId: req.user._id, status: "pending" });
        if (!request) return notFound(res, "Aucune demande en cours.");
        request.status = "cancelled";
        request.history.push({ status: "cancelled", by: "user", note: "Demande annulée par l'utilisateur." });
        await request.save();
        await notifyAdmins({ type: "deletion", title: "Suppression annulée", body: `${request.fullName} a annulé sa demande.`, data: { deletionId: String(request._id) } });
        publish("deletion_cancelled", { deletionId: String(request._id) });
        return res.json({ request });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// SUPPRESSION DU COMPTE — côté admin
// =====================================================================
const admin = [requireAuth, requireRole("admin")];

accountRouter.get("/api/admin/deletions", admin, async (req, res) => {
    try {
        const filter = req.query.status ? { status: { $in: String(req.query.status).split(",") } } : {};
        const list = await DeletionRequest.find(filter).sort({ createdAt: -1 }).limit(200).lean();
        const withBlockers = await Promise.all(list.map(async (d) => ({ ...d, blockers: d.status === "pending" ? await deletionBlockers(d.userId) : [] })));
        return res.json(withBlockers);
    } catch (e) {
        return serverError(res, e);
    }
});

/**
 * Exécuter (complete) ou refuser (reject, raison obligatoire).
 * Exécution = anonymisation : identité, coordonnées, position, appareils, historique de navigation, messages,
 * notifications et favoris effacés ; les COMMANDES sont conservées sans nom (obligation comptable),
 * les produits du vendeur sont retirés de la vente.
 */
accountRouter.post("/api/admin/deletions/:id", admin, validateObjectId, async (req, res) => {
    try {
        const request = await DeletionRequest.findById(req.params.id);
        if (!request) return notFound(res, "Demande introuvable.");
        if (request.status !== "pending") return res.status(400).json({ msg: "Demande déjà traitée." });
        const note = text(req.body.note);

        if (req.body.action === "reject") {
            if (note.length < 5) return res.status(400).json({ msg: "Indiquez la raison." });
            request.status = "rejected";
            request.decisionNote = note;
            request.history.push({ status: "rejected", by: "admin", note });
            await request.save();
            await notify(request.userId, { type: "account", title: "Suppression reportée", body: `Votre compte ne peut pas encore être supprimé : ${note}`, data: { deletionId: String(request._id) } });
            return res.json(request);
        }
        if (req.body.action !== "complete") return res.status(400).json({ msg: "Action inconnue." });

        const userId = request.userId;
        const user = await User.findById(userId);
        if (user) {
            // E-mail de confirmation AVANT d'effacer l'adresse.
            await sendMail({
                to: user.email,
                subject: "Votre compte StoreApp a été supprimé",
                text: `Bonjour ${user.fullName},\n\nVotre compte StoreApp et vos données personnelles ont été supprimés comme demandé.\nLes factures de vos commandes sont conservées sans nom, comme l'exige la loi.\n\nMerci d'avoir utilisé StoreApp.`,
            }).catch(() => {});
            await Promise.all([
                Product.updateMany({ vendorId: userId }, { $set: { quantity: 0, "moderation.status": "rejected", "moderation.reason": "Compte vendeur supprimé" } }),
                Activity.deleteMany({ userId }),
                Notification.deleteMany({ userId }),
                VendorApplication.updateMany({ userId }, { $set: { documents: {}, phone: "", legalName: "", businessNumber: "", address: {} } }),
                (async () => {
                    const convs = await Conversation.find({ $or: [{ buyerId: userId }, { vendorId: userId }] }).select("_id").lean();
                    await Message.deleteMany({ conversationId: { $in: convs.map((c) => c._id) } });
                    await Conversation.deleteMany({ _id: { $in: convs.map((c) => c._id) } });
                })(),
                Order.updateMany({ buyerId: userId }, { $set: { "shippingAddress.fullName": "Client supprimé", "shippingAddress.phone": "", "shippingAddress.line1": "", "shippingAddress.line2": "" } }),
            ]);
            Object.assign(user, {
                fullName: "Utilisateur supprimé",
                email: `supprime-${user._id}@deleted.storeapp`,
                password: await bcrypt.hash(crypto.randomBytes(32).toString("hex"), 10),
                phone: "", city: "", state: "", locality: "", storeName: "", storeDescription: "", avatarUrl: "", googleId: "",
                adminNote: "", location: { lat: null, lng: null, label: "", geocodedAt: null }, fcmTokens: [], status: "deleted", statusReason: "",
            });
            await user.save();
        }
        request.status = "completed";
        request.completedAt = new Date();
        request.decisionNote = note;
        request.history.push({ status: "completed", by: "admin", note: note || "Données personnelles supprimées." });
        await request.save();
        publish("account_deleted", { userId: String(userId) }); // l'app de l'utilisateur se déconnecte
        return res.json(request);
    } catch (e) {
        return handleError(res, e);
    }
});
