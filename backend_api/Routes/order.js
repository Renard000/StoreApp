import crypto from "crypto";
import { User } from "../Models/User.js";
import { track } from "../utils/activity.js";
import { publish } from "../utils/live.js";
import { money, notify } from "../utils/notify.js";
import { invalidateRecommendations } from "../utils/recommend.js";
import express from "express";
import mongoose from "mongoose";
import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { requireAuth } from "../middleware/auth.js";
import { handleError, notFound, serverError, validateObjectId } from "../utils/http.js";
import { CURRENCY, stripe } from "../utils/stripe.js";

/** Après un paiement : tendances, notifications, et événement « en direct » pour l'admin. */
async function onOrderPaid(order) {
    const buyer = await User.findById(order.buyerId).select("fullName location").lean();
    order.items.forEach((i) => track(order.buyerId, "purchase", { productId: i.productId, quantity: i.quantity }));
    invalidateRecommendations(order.buyerId);
    publish("order_paid", {
        orderId: String(order._id), receiptNumber: order.receiptNumber, total: order.total,
        buyerId: String(order.buyerId), buyerName: buyer?.fullName ?? "",
        city: order.shippingAddress?.city ?? "",
        location: buyer?.location?.lat != null ? { lat: buyer.location.lat, lng: buyer.location.lng } : null,
        items: order.items.map((i) => ({ name: i.productName, quantity: i.quantity })),
    });
    await notify(order.buyerId, { type: "order", title: "Paiement confirmé", body: `Commande #${order.receiptNumber} — ${money(order.total)}`, data: { orderId: String(order._id) } });
    const byVendor = new Map();
    order.items.forEach((i) => byVendor.set(String(i.vendorId), (byVendor.get(String(i.vendorId)) ?? 0) + i.unitPrice * i.quantity));
    for (const [vendorId, amount] of byVendor) {
        await notify(vendorId, { type: "order", title: "Nouvelle commande 🎉", body: `#${order.receiptNumber} — ${money(amount)} à préparer`, data: { orderId: String(order._id) } });
    }
}

export const orderRouter = express.Router();

const MAX_LINES = 50;
const MAX_QUANTITY = 99;
const POSTAL_CODE = /^[A-Za-z]\d[A-Za-z][ -]?\d[A-Za-z]\d$/; // code postal canadien
const PHONE = /^[+\d][\d\s().-]{6,19}$/;

const toCents = (dollars) => Math.round(dollars * 100);
const newReceiptNumber = () =>
    `R-${Date.now().toString(36).toUpperCase()}-${crypto.randomBytes(2).toString("hex").toUpperCase()}`;

/** Le panier envoyé par l'app : on ne garde QUE les identifiants et les quantités. Jamais les prix. */
function parseCartLines(items) {
    if (!Array.isArray(items) || items.length === 0) throw new CheckoutError("Votre panier est vide.");
    if (items.length > MAX_LINES) throw new CheckoutError("Trop d'articles dans le panier.");

    const quantities = new Map(); // fusionne les doublons
    for (const item of items) {
        const id = String(item?.productId ?? "");
        const quantity = Number(item?.quantity);
        if (!mongoose.isValidObjectId(id)) throw new CheckoutError("Article invalide dans le panier.");
        if (!Number.isInteger(quantity) || quantity < 1 || quantity > MAX_QUANTITY) {
            throw new CheckoutError("Quantité invalide dans le panier.");
        }
        quantities.set(id, (quantities.get(id) ?? 0) + quantity);
    }
    return quantities;
}

function parseShippingAddress(raw = {}) {
    const text = (value, max = 120) => (typeof value === "string" ? value.trim().slice(0, max) : "");
    const address = {
        fullName: text(raw.fullName),
        address: text(raw.address, 200),
        city: text(raw.city),
        postalCode: text(raw.postalCode, 10),
        phone: text(raw.phone, 20),
    };
    if (Object.values(address).some((v) => !v)) throw new CheckoutError("Adresse de livraison incomplète.");
    if (!POSTAL_CODE.test(address.postalCode)) throw new CheckoutError("Code postal invalide.");
    if (!PHONE.test(address.phone)) throw new CheckoutError("Numéro de téléphone invalide.");
    return address;
}

class CheckoutError extends Error {
    constructor(message, status = 400) {
        super(message);
        this.status = status;
    }
}

/**
 * Passe une commande en « payée » UNE seule fois, puis retire le stock.
 * Appelée par le webhook Stripe ET par la vérification de secours : le filtre status:"pending"
 * garantit que le stock n'est jamais retiré deux fois (idempotence).
 */
export async function markOrderPaid(paymentIntentId) {
    const order = await Order.findOneAndUpdate(
        { paymentIntentId, status: "pending" },
        { status: "paid", paidAt: new Date() },
        { returnDocument: "after" }, // valable avec toutes les versions récentes de Mongoose
    );
    if (!order) return null; // déjà traitée

    await Promise.all(order.items.map((item) =>
        // Pipeline de mise à jour : le stock ne descend jamais sous zéro.
        // updatePipeline: true → obligatoire depuis Mongoose 9 pour une mise à jour en tableau.
        Product.updateOne(
            { _id: item.productId },
            [{ $set: { quantity: { $max: [0, { $subtract: ["$quantity", item.quantity] }] } } }],
            { updatePipeline: true },
        )));
    onOrderPaid(order).catch((e) => console.error("Après-paiement :", e.message));
    return order;
}

// ---------- Passer à la caisse ----------
// Body : { items: [{ productId, quantity }], shippingAddress: {...} }
// Réponse : { orderId, clientSecret, total, currency }
orderRouter.post("/api/orders/checkout", requireAuth, async (req, res) => {
    let order;
    try {
        const quantities = parseCartLines(req.body.items);
        const shippingAddress = parseShippingAddress(req.body.shippingAddress);

        // Prix et stock lus dans la BASE, au moment de payer.
        const products = await Product.find({ _id: { $in: [...quantities.keys()] } }).lean();
        if (products.length !== quantities.size) {
            throw new CheckoutError("Un produit de votre panier n'est plus disponible.", 409);
        }

        const hidden = products.find((p) => ["pending", "rejected"].includes(p.moderation?.status));
        if (hidden) throw new CheckoutError(`« ${hidden.productName} » n'est pas disponible à la vente.`, 409);

        const items = products.map((product) => {
            const quantity = quantities.get(String(product._id));
            if (product.quantity < quantity) {
                throw new CheckoutError(
                    product.quantity === 0
                        ? `« ${product.productName} » est en rupture de stock.`
                        : `Il ne reste que ${product.quantity} « ${product.productName} ».`,
                    409,
                );
            }
            return {
                productId: product._id,
                vendorId: product.vendorId,
                productName: product.productName,
                image: product.images[0] ?? "",
                unitPrice: toCents(product.productPrice),
                quantity,
            };
        });
        const total = items.reduce((sum, item) => sum + item.unitPrice * item.quantity, 0);
        if (total < 50) throw new CheckoutError("Le montant minimum d'une commande est de 0,50 $.");

        order = await Order.create({
            buyerId: req.user._id,
            receiptNumber: newReceiptNumber(),
            items,
            total,
            currency: CURRENCY,
            shippingAddress,
        });

        // L'intention de paiement porte le MONTANT CALCULÉ PAR LE SERVEUR.
        const intent = await stripe.paymentIntents.create(
            {
                amount: total,
                currency: CURRENCY,
                automatic_payment_methods: { enabled: true },
                receipt_email: req.user.email,
                metadata: { orderId: String(order._id), receiptNumber: order.receiptNumber },
            },
            { idempotencyKey: `order-${order._id}` }, // une même commande = une seule intention, même si l'appel est rejoué
        );
        order.paymentIntentId = intent.id;
        await order.save();

        return res.status(201).json({
            orderId: order._id,
            clientSecret: intent.client_secret,
            total,
            currency: CURRENCY,
        });
    } catch (e) {
        if (order) await Order.updateOne({ _id: order._id }, { status: "failed" }).catch(() => {});
        if (e instanceof CheckoutError) return res.status(e.status).json({ msg: e.message });
        if (e?.type?.startsWith?.("Stripe")) {
            console.error("Stripe :", e.message);
            return res.status(502).json({ msg: "Le service de paiement est indisponible. Réessayez." });
        }
        return handleError(res, e);
    }
});

// ---------- Mes commandes ----------
orderRouter.get("/api/orders", requireAuth, async (req, res) => {
    try {
        const orders = await Order.find({ buyerId: req.user._id }).sort({ createdAt: -1 }).limit(50).lean();
        return res.json(orders);
    } catch (e) {
        return serverError(res, e);
    }
});

// ---------- Une commande (reçu) ----------
// Si elle est encore « pending », on demande l'état réel à Stripe : le reçu est juste
// même quand le webhook n'est pas configuré (développement en local).
orderRouter.get("/api/orders/:id", requireAuth, validateObjectId, async (req, res) => {
    try {
        let order = await Order.findById(req.params.id).lean();
        if (!order) return notFound(res, "Commande introuvable.");
        const isOwner = String(order.buyerId) === String(req.user._id);
        if (!isOwner && req.user.role !== "admin") return res.status(403).json({ msg: "Cette commande ne vous appartient pas." });

        if (order.status === "pending" && order.paymentIntentId) {
            const intent = await stripe.paymentIntents.retrieve(order.paymentIntentId);
            if (intent.status === "succeeded") {
                order = (await markOrderPaid(intent.id))?.toObject() ?? (await Order.findById(order._id).lean());
            }
        }
        return res.json(order);
    } catch (e) {
        return serverError(res, e);
    }
});

// ---------- Webhook Stripe ----------
// Stripe appelle cette route directement. La signature prouve que l'appel vient bien de Stripe.
// IMPORTANT : montée dans index.js AVANT express.json(), car la signature se vérifie sur le corps brut.
export async function stripeWebhook(req, res) {
    let event;
    try {
        event = stripe.webhooks.constructEvent(
            req.body,
            req.headers["stripe-signature"],
            process.env.STRIPE_WEBHOOK_SECRET,
        );
    } catch (e) {
        return res.status(400).send(`Signature invalide : ${e.message}`);
    }

    try {
        if (event.type === "payment_intent.succeeded") {
            await markOrderPaid(event.data.object.id);
        }
        return res.json({ received: true });
    } catch (e) {
        console.error(e);
        return res.status(500).end(); // Stripe réessaiera plus tard
    }
}
