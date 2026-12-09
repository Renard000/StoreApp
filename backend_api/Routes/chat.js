import express from "express";
import mongoose from "mongoose";
import { Conversation, Message } from "../Models/conversation.js";
import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { User } from "../Models/User.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";

export const chatRouter = express.Router();
const PAGE = 50;

const isId = (v) => typeof v === "string" && mongoose.isValidObjectId(v);

/** Rôle de l'utilisateur dans la conversation, ou null s'il n'y participe pas. */
function sideOf(conv, userId) {
    if (String(conv.buyerId) === String(userId)) return "buyer";
    if (String(conv.vendorId) === String(userId)) return "vendor";
    return null;
}

/** Forme renvoyée à l'app : « l'autre » personne, le produit lié, les non-lus de MON côté. */
async function present(convs, userId) {
    const otherIds = convs.map((c) => (sideOf(c, userId) === "buyer" ? c.vendorId : c.buyerId));
    const productIds = convs.map((c) => c.productId).filter(Boolean);
    const [users, products] = await Promise.all([
        User.find({ _id: { $in: otherIds } }).select("fullName storeName").lean(),
        Product.find({ _id: { $in: productIds } }).select("productName images productPrice").lean(),
    ]);
    const u = new Map(users.map((x) => [String(x._id), x]));
    const p = new Map(products.map((x) => [String(x._id), x]));
    return convs.map((c) => {
        const side = sideOf(c, userId);
        const otherId = side === "buyer" ? c.vendorId : c.buyerId;
        const other = u.get(String(otherId));
        const product = c.productId ? p.get(String(c.productId)) : null;
        return {
            _id: c._id,
            otherId,
            // Côté acheteur on parle à une boutique, côté vendeur à une personne.
            otherName: side === "buyer" ? (other?.storeName || other?.fullName || "Boutique") : (other?.fullName || "Client"),
            iAmVendor: side === "vendor",
            productId: product?._id ?? null,
            productName: product?.productName ?? "",
            productImage: product?.images?.[0] ?? "",
            lastMessage: c.lastMessage,
            lastAt: c.lastAt,
            unread: side === "buyer" ? c.unreadBuyer : c.unreadVendor,
        };
    });
}

// ---------- Ouvrir (ou retrouver) une discussion avec un vendeur ----------
chatRouter.post("/api/conversations", requireAuth, async (req, res) => {
    try {
        const { vendorId, buyerId, productId } = req.body;
        let pair;
        if (isId(buyerId)) {
            // Un VENDEUR écrit à un client : seulement si ce client lui a déjà acheté quelque chose.
            if (!["vendor", "admin"].includes(req.user.role)) return res.status(403).json({ msg: "Accès refusé." });
            const bought = await Order.exists({ buyerId, status: "paid", "items.vendorId": req.user._id });
            if (!bought) return res.status(403).json({ msg: "Ce client n'a pas commandé dans votre boutique." });
            pair = { buyerId, vendorId: req.user._id };
        } else {
            // Un acheteur écrit à une boutique.
            if (!isId(vendorId)) return res.status(400).json({ msg: "Vendeur invalide." });
            if (!(await User.exists({ _id: vendorId }))) return notFound(res, "Vendeur introuvable.");
            pair = { buyerId: req.user._id, vendorId };
        }
        if (String(pair.buyerId) === String(pair.vendorId)) return res.status(400).json({ msg: "Vous ne pouvez pas vous écrire à vous-même." });

        const update = { $setOnInsert: { ...pair, lastAt: new Date() } };
        if (isId(productId)) update.$set = { productId }; // le dernier produit consulté s'affiche en tête
        const conv = await Conversation.findOneAndUpdate(pair, update, { upsert: true, returnDocument: "after", lean: true });
        const [view] = await present([conv], req.user._id);
        return res.status(201).json(view);
    } catch (e) {
        return handleError(res, e);
    }
});

// ---------- Mes discussions (acheteur ET vendeur) ----------
chatRouter.get("/api/conversations", requireAuth, async (req, res) => {
    try {
        const me = req.user._id;
        const convs = await Conversation.find({ $or: [{ buyerId: me }, { vendorId: me }] })
            .sort({ lastAt: -1 }).limit(100).lean();
        return res.json(await present(convs, me));
    } catch (e) {
        return serverError(res, e);
    }
});

// Nombre total de messages non lus (pastille dans l'app).
chatRouter.get("/api/conversations/unread", requireAuth, async (req, res) => {
    try {
        const me = req.user._id;
        const [r] = await Conversation.aggregate([
            { $match: { $or: [{ buyerId: me }, { vendorId: me }] } },
            { $group: { _id: null, n: { $sum: { $cond: [{ $eq: ["$buyerId", me] }, "$unreadBuyer", "$unreadVendor"] } } } },
        ]);
        return res.json({ count: r?.n ?? 0 });
    } catch (e) {
        return serverError(res, e);
    }
});

async function loadConversation(req, res) {
    const conv = await Conversation.findById(req.params.id).lean();
    if (!conv) { notFound(res, "Discussion introuvable."); return null; }
    const side = sideOf(conv, req.user._id);
    if (!side) { res.status(403).json({ msg: "Cette discussion ne vous concerne pas." }); return null; }
    return { conv, side };
}

// ---------- Messages ----------
// ?after=<date ISO> : seulement les nouveaux (l'app interroge toutes les quelques secondes).
// Lire marque la discussion comme lue pour MOI.
chatRouter.get("/api/conversations/:id/messages", requireAuth, validateObjectId, async (req, res) => {
    try {
        const found = await loadConversation(req, res);
        if (!found) return;
        const filter = { conversationId: found.conv._id };
        const after = new Date(req.query.after);
        if (!Number.isNaN(after.getTime())) filter.createdAt = { $gt: after };

        const messages = await Message.find(filter).sort({ createdAt: -1 }).limit(PAGE).lean();
        await Conversation.updateOne({ _id: found.conv._id }, { $set: { [found.side === "buyer" ? "unreadBuyer" : "unreadVendor"]: 0 } });
        return res.json(messages.reverse());
    } catch (e) {
        return serverError(res, e);
    }
});

chatRouter.post("/api/conversations/:id/messages", requireAuth, validateObjectId, async (req, res) => {
    try {
        const found = await loadConversation(req, res);
        if (!found) return;
        const text = typeof req.body.text === "string" ? req.body.text.trim() : "";
        if (!text) return res.status(400).json({ msg: "Le message est vide." });

        const message = await new Message({ conversationId: found.conv._id, senderId: req.user._id, text }).save();
        // L'AUTRE personne a un message non lu de plus.
        await Conversation.updateOne(
            { _id: found.conv._id },
            {
                $set: { lastMessage: text.slice(0, 120), lastAt: message.createdAt },
                $inc: { [found.side === "buyer" ? "unreadVendor" : "unreadBuyer"]: 1 },
            },
        );
        return res.status(201).json(message);
    } catch (e) {
        return handleError(res, e);
    }
});
