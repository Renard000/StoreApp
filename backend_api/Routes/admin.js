import express from "express";
import mongoose from "mongoose";
import { Activity } from "../Models/activity.js";
import { Notification } from "../Models/notification.js";
import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { REFUND_OPEN, Refund } from "../Models/refund.js";
import { User } from "../Models/User.js";
import { VendorApplication } from "../Models/vendorApplication.js";
import { requireAuth, requireAuthStream, requireRole } from "../middleware/auth.js";
import { geocodeUser } from "../utils/geocode.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { liveBus, publish, recentEvents } from "../utils/live.js";
import { money, notify } from "../utils/notify.js";
import { buildProfile, recommendFor } from "../utils/recommend.js";
import { addHistory, escalateOverdue, executeRefund } from "../utils/refunds.js";
import { missingFields } from "./applications.js";

export const adminRouter = express.Router();
const admin = [requireAuth, requireRole("admin")];
const DAY = 24 * 3600 * 1000;
const text = (v, max = 1000) => (typeof v === "string" ? v.trim().slice(0, max) : "");
const escapeRegex = (v) => v.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
const oid = (id) => new mongoose.Types.ObjectId(String(id));
const startOfToday = () => { const d = new Date(); d.setHours(0, 0, 0, 0); return d; };

// =====================================================================
// TEMPS RÉEL (Server-Sent Events) — le tableau de bord reçoit chaque achat, inscription, dossier… instantanément.
// =====================================================================
adminRouter.get("/api/admin/live", requireAuthStream, requireRole("admin"), (req, res) => {
    res.set({ "Content-Type": "text/event-stream", "Cache-Control": "no-cache", Connection: "keep-alive", "X-Accel-Buffering": "no" });
    res.flushHeaders();
    const send = (event) => res.write(`id: ${event.id}\nevent: ${event.type}\ndata: ${JSON.stringify(event)}\n\n`);
    recentEvents().forEach(send);                        // activité récente au chargement
    liveBus.on("event", send);
    const heartbeat = setInterval(() => res.write(": ping\n\n"), 25_000); // garde la connexion ouverte
    req.on("close", () => { clearInterval(heartbeat); liveBus.off("event", send); });
});

// =====================================================================
// VUE D'ENSEMBLE
// =====================================================================
adminRouter.get("/api/admin/overview", admin, async (_req, res) => {
    try {
        await escalateOverdue();
        const today = startOfToday();
        const [byRole, newToday, ordersToday, salesAll, pendingApps, openRefunds, pendingProducts, online] = await Promise.all([
            User.aggregate([{ $group: { _id: "$role", n: { $sum: 1 } } }]),
            User.countDocuments({ createdAt: { $gte: today } }),
            Order.aggregate([{ $match: { status: "paid", paidAt: { $gte: today } } }, { $group: { _id: null, n: { $sum: 1 }, total: { $sum: "$total" } } }]),
            Order.aggregate([{ $match: { status: "paid" } }, { $group: { _id: null, n: { $sum: 1 }, total: { $sum: "$total" }, refunded: { $sum: "$refundedTotal" } } }]),
            VendorApplication.countDocuments({ status: { $in: ["submitted", "under_review"] } }),
            Refund.countDocuments({ status: { $in: ["escalated", "failed"] } }),
            Product.countDocuments({ "moderation.status": "pending" }),
            User.countDocuments({ lastSeenAt: { $gte: new Date(Date.now() - 5 * 60 * 1000) } }),
        ]);
        const roles = Object.fromEntries(byRole.map((r) => [r._id, r.n]));
        return res.json({
            users: { buyer: roles.buyer ?? 0, vendor: roles.vendor ?? 0, admin: roles.admin ?? 0, newToday, online },
            today: { orders: ordersToday[0]?.n ?? 0, revenue: ordersToday[0]?.total ?? 0 },
            allTime: { orders: salesAll[0]?.n ?? 0, revenue: salesAll[0]?.total ?? 0, refunded: salesAll[0]?.refunded ?? 0 },
            todo: { applications: pendingApps, refunds: openRefunds, products: pendingProducts },
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// UTILISATEURS
// =====================================================================
adminRouter.get("/api/admin/users", admin, async (req, res) => {
    try {
        const page = Math.max(1, Number.parseInt(req.query.page, 10) || 1);
        const limit = Math.min(100, Math.max(1, Number.parseInt(req.query.limit, 10) || 20));
        const filter = {};
        const q = text(req.query.q, 80);
        if (q) filter.$or = [{ fullName: { $regex: escapeRegex(q), $options: "i" } }, { email: { $regex: escapeRegex(q), $options: "i" } }, { storeName: { $regex: escapeRegex(q), $options: "i" } }];
        if (["buyer", "vendor", "admin"].includes(req.query.role)) filter.role = req.query.role;
        if (["active", "suspended", "banned", "deleted"].includes(req.query.status)) filter.status = req.query.status;
        const [users, total] = await Promise.all([
            User.find(filter).select("-password").sort({ createdAt: -1 }).skip((page - 1) * limit).limit(limit).lean(),
            User.countDocuments(filter),
        ]);
        // Statistiques d'achat pour la page (une seule agrégation).
        const ids = users.map((u) => u._id);
        const stats = await Order.aggregate([
            { $match: { buyerId: { $in: ids }, status: "paid" } },
            { $group: { _id: "$buyerId", orders: { $sum: 1 }, spent: { $sum: { $subtract: ["$total", { $ifNull: ["$refundedTotal", 0] }] } }, last: { $max: "$paidAt" } } },
        ]);
        const byId = new Map(stats.map((s) => [String(s._id), s]));
        return res.json({
            items: users.map((u) => ({ ...u, stats: { orders: byId.get(String(u._id))?.orders ?? 0, spent: byId.get(String(u._id))?.spent ?? 0, lastOrderAt: byId.get(String(u._id))?.last ?? null } })),
            total, page, pages: Math.max(1, Math.ceil(total / limit)),
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// Fiche complète d'un utilisateur : profil, achats, ventes, dossier, remboursements, notifications.
adminRouter.get("/api/admin/users/:id", admin, validateObjectId, async (req, res) => {
    try {
        const user = await User.findById(req.params.id).select("-password").lean();
        if (!user) return notFound(res, "Utilisateur introuvable.");
        const id = user._id;
        const [orders, buyerStats, products, sales, applications, refundsAsBuyer, refundsAsVendor, notifications] = await Promise.all([
            Order.find({ buyerId: id }).sort({ createdAt: -1 }).limit(30).lean(),
            Order.aggregate([{ $match: { buyerId: id, status: "paid" } }, { $group: { _id: null, n: { $sum: 1 }, total: { $sum: "$total" }, refunded: { $sum: "$refundedTotal" } } }]),
            Product.find({ vendorId: id }).sort({ createdAt: -1 }).limit(50).lean(),
            Order.aggregate([
                { $match: { status: "paid", "items.vendorId": id } }, { $unwind: "$items" }, { $match: { "items.vendorId": id } },
                { $group: { _id: null, orders: { $addToSet: "$_id" }, gross: { $sum: { $multiply: ["$items.unitPrice", "$items.quantity"] } }, units: { $sum: "$items.quantity" }, paidOut: { $sum: "$items.vendorAmount" }, refunded: { $sum: "$items.refundedAmount" } } },
            ]),
            VendorApplication.find({ userId: id }).sort({ createdAt: -1 }).lean(),
            Refund.find({ buyerId: id }).sort({ createdAt: -1 }).limit(30).lean(),
            Refund.find({ vendorId: id }).sort({ createdAt: -1 }).limit(30).lean(),
            Notification.find({ userId: id }).sort({ createdAt: -1 }).limit(30).lean(),
        ]);
        const s = sales[0];
        return res.json({
            user,
            buyer: { orders: buyerStats[0]?.n ?? 0, spent: buyerStats[0]?.total ?? 0, refunded: buyerStats[0]?.refunded ?? 0, recentOrders: orders },
            vendor: { products, orders: s?.orders.length ?? 0, gross: s?.gross ?? 0, units: s?.units ?? 0, paidOut: s?.paidOut ?? 0, refunded: s?.refunded ?? 0 },
            applications, refundsAsBuyer, refundsAsVendor, notifications,
        });
    } catch (e) {
        return serverError(res, e);
    }
});

/**
 * Modifier un compte : rôle, statut (actif / suspendu / fermé) avec raison, vérifié, note interne, infos de profil.
 * L'utilisateur est notifié de chaque changement qui le concerne.
 */
adminRouter.patch("/api/admin/users/:id", admin, validateObjectId, async (req, res) => {
    try {
        const user = await User.findById(req.params.id);
        if (!user) return notFound(res, "Utilisateur introuvable.");
        if (String(user._id) === String(req.user._id) && (req.body.role || req.body.status)) {
            return res.status(400).json({ msg: "Vous ne pouvez pas changer votre propre rôle ou statut." });
        }
        const messages = [];
        if (["buyer", "vendor", "admin"].includes(req.body.role) && req.body.role !== user.role) {
            user.role = req.body.role;
            messages.push(req.body.role === "vendor" ? "Votre compte est maintenant vendeur." : `Votre rôle est maintenant « ${req.body.role} ».`);
        }
        if (["active", "suspended", "banned"].includes(req.body.status) && req.body.status !== user.status) {
            user.status = req.body.status;
            user.statusReason = text(req.body.statusReason, 300);
            if (req.body.status === "active") messages.push("Votre compte est réactivé. Bon retour sur StoreApp !");
        }
        if (typeof req.body.verified === "boolean" && req.body.verified !== user.verified) {
            user.verified = req.body.verified;
            if (user.verified) messages.push("Votre compte est maintenant vérifié ✔︎");
        }
        if (typeof req.body.adminNote === "string") user.adminNote = text(req.body.adminNote);
        for (const key of ["fullName", "city", "state", "locality", "phone", "storeName", "storeDescription"]) {
            if (typeof req.body[key] === "string") user[key] = text(req.body[key], key === "storeDescription" ? 300 : 100);
        }
        const addressChanged = user.isModified("city") || user.isModified("state") || user.isModified("locality");
        await user.save();
        if (addressChanged) geocodeUser(user._id).catch(() => {});
        for (const body of messages) await notify(user._id, { type: "account", title: "Mise à jour de votre compte", body });
        const { password: _p, ...safe } = user.toObject();
        return res.json(safe);
    } catch (e) {
        return handleError(res, e);
    }
});

// Envoyer un message / une notification à un utilisateur.
adminRouter.post("/api/admin/users/:id/notify", admin, validateObjectId, async (req, res) => {
    try {
        const title = text(req.body.title, 140), body = text(req.body.body, 2000);
        if (!title) return res.status(400).json({ msg: "Titre obligatoire." });
        if (!(await User.exists({ _id: req.params.id }))) return notFound(res, "Utilisateur introuvable.");
        return res.status(201).json(await notify(req.params.id, { type: "admin", title, body }));
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// TENDANCES & RECOMMANDATIONS
// =====================================================================

// Profil d'un client + recommandations calculées par l'algorithme (avec la raison de chacune).
adminRouter.get("/api/admin/users/:id/insights", admin, validateObjectId, async (req, res) => {
    try {
        const profile = await buildProfile(req.params.id);
        const recommendations = await recommendFor(req.params.id, 12, { fresh: true });
        const { _maps, ...rest } = profile;
        const productIds = [...new Set(rest.recent.filter((e) => e.productId).map((e) => String(e.productId)))];
        const names = new Map((await Product.find({ _id: { $in: productIds } }).select("productName").lean()).map((p) => [String(p._id), p.productName]));
        return res.json({
            ...rest,
            recent: rest.recent.map((e) => ({ ...e, productName: e.productId ? names.get(String(e.productId)) ?? "" : "" })),
            recommendations: recommendations.map((r) => ({
                productId: r.product._id, name: r.product.productName, price: r.product.productPrice, image: r.product.images?.[0] ?? "",
                category: r.product.category, subCategory: r.product.subCategory, score: r.score, reason: r.reason, parts: r.parts,
            })),
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// Envoyer une sélection personnalisée au client (apparaît dans ses notifications, chaque produit cliquable).
adminRouter.post("/api/admin/users/:id/recommend", admin, validateObjectId, async (req, res) => {
    try {
        const ids = (Array.isArray(req.body.productIds) ? req.body.productIds : []).filter((id) => mongoose.isValidObjectId(id)).slice(0, 10);
        if (!ids.length) return res.status(400).json({ msg: "Choisissez au moins un produit." });
        const products = await Product.find({ _id: { $in: ids } }).select("productName").lean();
        const message = text(req.body.message, 500) || "Nous avons sélectionné ces produits pour vous.";
        const n = await notify(req.params.id, {
            type: "recommendation", title: "Une sélection rien que pour vous ✨",
            body: `${message}\n${products.map((p) => `• ${p.productName}`).join("\n")}`,
            data: { productIds: products.map((p) => String(p._id)) },
        });
        return res.status(201).json(n);
    } catch (e) {
        return serverError(res, e);
    }
});

// Tendances globales sur N jours.
adminRouter.get("/api/admin/trends", admin, async (req, res) => {
    try {
        const days = Math.min(365, Math.max(1, Number.parseInt(req.query.days, 10) || 30));
        const since = new Date(Date.now() - days * DAY);
        const [searches, zero, viewed, bought, categories, perDay, funnel] = await Promise.all([
            Activity.aggregate([{ $match: { type: "search", at: { $gte: since } } }, { $group: { _id: "$query", n: { $sum: 1 }, users: { $addToSet: "$userId" } } }, { $sort: { n: -1 } }, { $limit: 15 }, { $project: { n: 1, users: { $size: "$users" } } }]),
            Activity.aggregate([{ $match: { type: "search", resultCount: 0, at: { $gte: since } } }, { $group: { _id: "$query", n: { $sum: 1 } } }, { $sort: { n: -1 } }, { $limit: 10 }]),
            Activity.aggregate([{ $match: { type: "view", at: { $gte: since } } }, { $group: { _id: "$productId", n: { $sum: 1 } } }, { $sort: { n: -1 } }, { $limit: 10 }]),
            Activity.aggregate([{ $match: { type: "purchase", at: { $gte: since } } }, { $group: { _id: "$productId", n: { $sum: "$quantity" } } }, { $sort: { n: -1 } }, { $limit: 10 }]),
            Activity.aggregate([{ $match: { type: { $in: ["view", "browse", "purchase"] }, category: { $ne: "" }, at: { $gte: since } } }, { $group: { _id: "$category", n: { $sum: 1 } } }, { $sort: { n: -1 } }, { $limit: 10 }]),
            Activity.aggregate([
                { $match: { at: { $gte: since } } },
                { $group: { _id: { day: { $dateToString: { format: "%Y-%m-%d", date: "$at" } }, type: "$type" }, n: { $sum: 1 } } },
                { $sort: { "_id.day": 1 } },
            ]),
            Activity.aggregate([{ $match: { at: { $gte: since }, type: { $in: ["view", "add_to_cart", "purchase"] } } }, { $group: { _id: "$type", users: { $addToSet: "$userId" } } }, { $project: { users: { $size: "$users" } } }]),
        ]);
        const productIds = [...viewed, ...bought].map((r) => r._id).filter(Boolean);
        const names = new Map((await Product.find({ _id: { $in: productIds } }).select("productName images productPrice").lean()).map((p) => [String(p._id), p]));
        const withName = (rows) => rows.map((r) => ({ productId: r._id, name: names.get(String(r._id))?.productName ?? "(supprimé)", image: names.get(String(r._id))?.images?.[0] ?? "", n: r.n }));
        const days_ = new Map();
        perDay.forEach((r) => { const d = days_.get(r._id.day) ?? { day: r._id.day }; d[r._id.type] = r.n; days_.set(r._id.day, d); });
        const f = Object.fromEntries(funnel.map((r) => [r._id, r.users]));
        return res.json({
            days,
            topSearches: searches.map((s) => ({ query: s._id, n: s.n, users: s.users })),
            zeroResultSearches: zero.map((s) => ({ query: s._id, n: s.n })),
            topViewed: withName(viewed), topPurchased: withName(bought),
            topCategories: categories.map((c) => ({ category: c._id, n: c.n })),
            perDay: [...days_.values()],
            funnel: { view: f.view ?? 0, add_to_cart: f.add_to_cart ?? 0, purchase: f.purchase ?? 0 },
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// CARTE
// =====================================================================
adminRouter.get("/api/admin/map", admin, async (_req, res) => {
    try {
        const users = await User.find({ "location.lat": { $ne: null } }).select("fullName storeName role status city state location lastSeenAt").lean();
        const lastOrders = await Order.aggregate([{ $match: { status: "paid" } }, { $group: { _id: "$buyerId", last: { $max: "$paidAt" }, n: { $sum: 1 } } }]);
        const byId = new Map(lastOrders.map((o) => [String(o._id), o]));
        const withoutLocation = await User.countDocuments({ "location.lat": null, $or: [{ city: { $ne: "" } }, { state: { $ne: "" } }] });
        return res.json({
            users: users.map((u) => ({ ...u, orders: byId.get(String(u._id))?.n ?? 0, lastOrderAt: byId.get(String(u._id))?.last ?? null })),
            withoutLocation,
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// Positionner les comptes qui ont une adresse mais pas encore de coordonnées (1 par seconde, en arrière-plan).
adminRouter.post("/api/admin/map/geocode", admin, async (_req, res) => {
    try {
        const users = await User.find({ "location.lat": null, $or: [{ city: { $ne: "" } }, { state: { $ne: "" } }] }).select("_id").limit(200).lean();
        (async () => { for (const u of users) await geocodeUser(u._id); publish("map_updated", { count: users.length }); })();
        return res.status(202).json({ queued: users.length });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// DOSSIERS VENDEUR
// =====================================================================
const APP_MESSAGES = {
    under_review: { title: "Votre dossier est en cours d'examen 🔎", body: "Un membre de l'équipe StoreApp vérifie vos informations." },
    needs_info: { title: "Votre dossier est incomplet ✏️", body: "Des éléments manquent. Ouvrez votre dossier pour les compléter." },
    approved: { title: "Bienvenue parmi les vendeurs StoreApp ! 🎉", body: "Votre boutique est ouverte. Ajoutez vos premiers produits depuis l'Espace vendeur, puis reliez votre compte bancaire dans « Mes gains »." },
    rejected: { title: "Votre demande n'a pas été acceptée", body: "" },
};

adminRouter.get("/api/admin/applications", admin, async (req, res) => {
    try {
        const filter = {};
        if (typeof req.query.status === "string" && req.query.status) filter.status = { $in: req.query.status.split(",") };
        const apps = await VendorApplication.find(filter).sort({ updatedAt: -1 }).limit(200).populate("userId", "fullName email city").lean();
        return res.json(apps.map((a) => ({ ...a, missingNow: missingFields(a) })));
    } catch (e) {
        return serverError(res, e);
    }
});

adminRouter.get("/api/admin/applications/:id", admin, validateObjectId, async (req, res) => {
    try {
        const app = await VendorApplication.findById(req.params.id).populate("userId", "fullName email city state role createdAt").lean();
        return app ? res.json({ ...app, missingNow: missingFields(app) }) : notFound(res, "Dossier introuvable.");
    } catch (e) {
        return serverError(res, e);
    }
});

/**
 * Faire avancer un dossier : under_review | needs_info (missing[] + note) | approved | rejected (reason obligatoire).
 * Chaque étape est notifiée à l'utilisateur ; l'approbation ouvre la boutique et envoie le message de bienvenue.
 */
adminRouter.post("/api/admin/applications/:id/review", admin, validateObjectId, async (req, res) => {
    try {
        const app = await VendorApplication.findById(req.params.id);
        if (!app) return notFound(res, "Dossier introuvable.");
        const status = req.body.status;
        if (!["under_review", "needs_info", "approved", "rejected"].includes(status)) return res.status(400).json({ msg: "Étape invalide." });
        if (["approved", "rejected", "withdrawn"].includes(app.status)) return res.status(400).json({ msg: "Ce dossier est déjà clôturé." });
        const note = text(req.body.note);
        const missing = Array.isArray(req.body.missing) ? req.body.missing.filter((m) => typeof m === "string").map((m) => m.slice(0, 120)).slice(0, 20) : [];
        if (status === "needs_info" && !missing.length && !note) return res.status(400).json({ msg: "Indiquez ce qui manque." });
        if (status === "rejected" && note.length < 5) return res.status(400).json({ msg: "Indiquez la raison du refus." });

        app.status = status;
        app.missing = status === "needs_info" ? missing : [];
        if (status === "rejected") app.decisionReason = note;
        if (["approved", "rejected"].includes(status)) { app.decidedAt = new Date(); app.reviewedBy = req.user._id; }
        app.history.push({ status, by: "admin", note: status === "needs_info" ? [note, ...missing.map((m) => `• ${m}`)].filter(Boolean).join("\n") : note });
        await app.save();

        if (status === "approved") {
            await User.updateOne({ _id: app.userId }, {
                $set: {
                    role: "vendor", storeName: app.storeName, storeDescription: app.description.slice(0, 300), phone: app.phone,
                    city: app.address.city, state: app.address.state, locality: app.address.line1, verified: true,
                },
            });
            geocodeUser(app.userId).catch(() => {});
        }
        const m = APP_MESSAGES[status];
        const body = status === "rejected" ? `Raison : ${note}. Vous pourrez déposer une nouvelle demande.`
            : status === "needs_info" ? `${m.body}${missing.length ? `\nÀ fournir : ${missing.join(", ")}.` : ""}${note ? `\n${note}` : ""}`
            : `${m.body}${note ? `\n${note}` : ""}`;
        await notify(app.userId, { type: status === "approved" ? "welcome" : "application", title: m.title, body, data: { applicationId: String(app._id), status } });
        publish("application_" + status, { applicationId: String(app._id), storeName: app.storeName });
        return res.json(app);
    } catch (e) {
        return handleError(res, e);
    }
});

// =====================================================================
// REMBOURSEMENTS (litiges)
// =====================================================================
adminRouter.get("/api/admin/refunds", admin, async (req, res) => {
    try {
        await escalateOverdue();
        const filter = {};
        if (req.query.status === "open") filter.status = { $in: REFUND_OPEN };
        else if (typeof req.query.status === "string" && req.query.status) filter.status = { $in: req.query.status.split(",") };
        const refunds = await Refund.find(filter).sort({ updatedAt: -1 }).limit(200)
            .populate("buyerId", "fullName email").populate("vendorId", "fullName storeName").lean();
        return res.json(refunds);
    } catch (e) {
        return serverError(res, e);
    }
});

/** L'admin tranche : refund (total ou montant partiel en $) | reject (raison). restock possible. Fonctionne aussi pour relancer un échec. */
adminRouter.post("/api/admin/refunds/:id/decide", admin, validateObjectId, async (req, res) => {
    try {
        const refund = await Refund.findById(req.params.id);
        if (!refund) return notFound(res, "Demande introuvable.");
        if (["refunded", "rejected", "cancelled"].includes(refund.status)) return res.status(400).json({ msg: "Demande déjà clôturée." });
        const note = text(req.body.note);
        if (req.body.decision === "refund") {
            const amount = req.body.amount != null && req.body.amount !== "" ? Math.round(Number(req.body.amount) * 100) : refund.requestedAmount;
            if (!Number.isFinite(amount) || amount <= 0) return res.status(400).json({ msg: "Montant invalide." });
            return res.json(await executeRefund(refund._id, { amount, restock: Boolean(req.body.restock), by: "admin", note }));
        }
        if (req.body.decision === "reject") {
            if (note.length < 5) return res.status(400).json({ msg: "Indiquez la raison." });
            addHistory(refund, "rejected", "admin", note);
            refund.decidedBy = "admin"; refund.decisionNote = note;
            await refund.save();
            await notify(refund.buyerId, { type: "refund", title: "Décision de StoreApp", body: `#${refund.receiptNumber} : remboursement refusé. ${note}`, data: { refundId: String(refund._id) } });
            await notify(refund.vendorId, { type: "refund", title: "Litige clos en votre faveur", body: `#${refund.receiptNumber} : ${note}`, data: { refundId: String(refund._id) } });
            return res.json(refund);
        }
        return res.status(400).json({ msg: "Décision inconnue." });
    } catch (e) {
        return res.status(400).json({ msg: e.message });
    }
});

/** Remboursement à l'initiative de l'admin (geste commercial, fraude…) : articles choisis ou montant libre. */
adminRouter.post("/api/admin/orders/:id/refund", admin, validateObjectId, async (req, res) => {
    try {
        const order = await Order.findById(req.params.id);
        if (!order || order.status !== "paid") return notFound(res, "Commande payée introuvable.");
        const note = text(req.body.note) || "Remboursement à l'initiative de StoreApp.";
        const wanted = Array.isArray(req.body.items) && req.body.items.length
            ? req.body.items.map((w) => ({ line: order.items.id(w.itemId), qty: Number.parseInt(w.quantity, 10) })).filter((w) => w.line && w.qty > 0)
            : order.items.map((line) => ({ line, qty: line.quantity - (line.refundedQuantity ?? 0) })).filter((w) => w.qty > 0);
        if (!wanted.length) return res.status(400).json({ msg: "Rien à rembourser." });
        const byVendor = new Map();
        wanted.forEach((w) => { const k = String(w.line.vendorId); byVendor.set(k, [...(byVendor.get(k) ?? []), w]); });
        const customTotal = req.body.amount != null && req.body.amount !== "" ? Math.round(Number(req.body.amount) * 100) : null;
        const grand = wanted.reduce((s, w) => s + w.line.unitPrice * w.qty, 0);
        const results = [];
        for (const [vendorId, lines] of byVendor) {
            const gross = lines.reduce((s, w) => s + w.line.unitPrice * w.qty, 0);
            const amount = customTotal != null ? Math.round((customTotal * gross) / grand) : gross;
            const refund = new Refund({
                orderId: order._id, buyerId: order.buyerId, vendorId, receiptNumber: order.receiptNumber,
                items: lines.map((w) => ({ itemId: w.line._id, productId: w.line.productId, productName: w.line.productName, image: w.line.image, unitPrice: w.line.unitPrice, quantity: w.qty })),
                requestedAmount: amount, reason: "other", details: note, history: [],
            });
            addHistory(refund, "escalated", "admin", note);
            await refund.save();
            results.push(await executeRefund(refund._id, { amount, restock: Boolean(req.body.restock), by: "admin", note }));
        }
        return res.status(201).json(results);
    } catch (e) {
        return res.status(400).json({ msg: e.message });
    }
});

// Commandes (toutes) avec filtre de statut, pour l'admin.
adminRouter.get("/api/admin/orders", admin, async (req, res) => {
    try {
        const page = Math.max(1, Number.parseInt(req.query.page, 10) || 1);
        const filter = {};
        if (["pending", "paid", "failed", "cancelled"].includes(req.query.status)) filter.status = req.query.status;
        if (["partial", "full"].includes(req.query.refund)) filter.refundStatus = req.query.refund;
        const [items, total] = await Promise.all([
            Order.find(filter).sort({ createdAt: -1 }).skip((page - 1) * 30).limit(30).populate("buyerId", "fullName email").lean(),
            Order.countDocuments(filter),
        ]);
        return res.json({ items, total, page, pages: Math.max(1, Math.ceil(total / 30)) });
    } catch (e) {
        return serverError(res, e);
    }
});

// =====================================================================
// MODÉRATION DES PRODUITS
// =====================================================================
adminRouter.get("/api/admin/products", admin, async (req, res) => {
    try {
        const status = ["pending", "approved", "rejected"].includes(req.query.moderation) ? req.query.moderation : "pending";
        return res.json(await Product.find({ "moderation.status": status }).sort({ updatedAt: -1 }).limit(200).populate("vendorId", "fullName storeName").lean());
    } catch (e) {
        return serverError(res, e);
    }
});

adminRouter.post("/api/admin/products/:id/moderate", admin, validateObjectId, async (req, res) => {
    try {
        const product = await Product.findById(req.params.id);
        if (!product) return notFound(res, "Produit introuvable.");
        const status = req.body.status;
        if (!["approved", "rejected"].includes(status)) return res.status(400).json({ msg: "Décision invalide." });
        const reason = text(req.body.reason, 500);
        if (status === "rejected" && reason.length < 5) return res.status(400).json({ msg: "Indiquez la raison du refus." });
        product.moderation = { status, reason: status === "rejected" ? reason : "", reviewedAt: new Date() };
        await product.save();
        await notify(product.vendorId, status === "approved"
            ? { type: "moderation", title: "Produit approuvé ✅", body: `« ${product.productName} » est maintenant visible par tous les clients.`, data: { productId: String(product._id) } }
            : { type: "moderation", title: "Produit refusé", body: `« ${product.productName} » : ${reason}. Corrigez-le puis enregistrez-le pour une nouvelle vérification.`, data: { productId: String(product._id) } });
        return res.json(product);
    } catch (e) {
        return handleError(res, e);
    }
});

export { money, oid };
