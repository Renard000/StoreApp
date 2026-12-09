import express from "express";
import mongoose from "mongoose";
import { FULFILLMENT_STATUSES, Order } from "../Models/order.js";
import { Product } from "../Models/product.js";
import { requireAuth, requireRole } from "../middleware/auth.js";
import { notFound, serverError, validateObjectId } from "../utils/http.js";
import { payVendorForOrder } from "../utils/payouts.js";

export const vendorRouter = express.Router();
const vendorOnly = [requireAuth, requireRole("vendor", "admin")];
const LOW_STOCK = 3;

/** Ne garde que les lignes du vendeur : il ne voit jamais les articles des autres boutiques. */
function forVendor(order, vendorId) {
    const items = order.items.filter((i) => String(i.vendorId) === String(vendorId));
    const subtotal = items.reduce((sum, i) => sum + i.unitPrice * i.quantity, 0);
    const statuses = new Set(items.map((i) => i.fulfillment ?? "processing"));
    // Statut global pour ce vendeur : le moins avancé de ses articles.
    const fulfillment = FULFILLMENT_STATUSES.find((s) => statuses.has(s)) ?? "processing";
    return {
        _id: order._id,
        receiptNumber: order.receiptNumber,
        createdAt: order.createdAt,
        paidAt: order.paidAt,
        buyerId: order.buyerId,
        shippingAddress: order.shippingAddress,
        items,
        subtotal,
        fulfillment,
    };
}

// ---------- Tableau de bord ----------
vendorRouter.get("/api/vendor/dashboard", vendorOnly, async (req, res) => {
    try {
        const vendorId = req.user._id;
        const startOfDay = new Date(); startOfDay.setHours(0, 0, 0, 0);
        const [productCount, lowStock, sales] = await Promise.all([
            Product.countDocuments({ vendorId }),
            Product.countDocuments({ vendorId, quantity: { $lte: LOW_STOCK } }),
            Order.aggregate([
                { $match: { status: "paid", "items.vendorId": new mongoose.Types.ObjectId(String(vendorId)) } },
                { $unwind: "$items" },
                { $match: { "items.vendorId": new mongoose.Types.ObjectId(String(vendorId)) } },
                {
                    $group: {
                        _id: null,
                        revenue: { $sum: { $multiply: ["$items.unitPrice", "$items.quantity"] } },
                        today: { $sum: { $cond: [{ $gte: ["$paidAt", startOfDay] }, { $multiply: ["$items.unitPrice", "$items.quantity"] }, 0] } },
                        unitsSold: { $sum: "$items.quantity" },
                        orders: { $addToSet: "$_id" },
                        toShip: { $addToSet: { $cond: [{ $eq: [{ $ifNull: ["$items.fulfillment", "processing"] }, "processing"] }, "$_id", "$$REMOVE"] } },
                    },
                },
            ]),
        ]);
        const s = sales[0];
        return res.json({
            productCount,
            lowStock,
            revenue: s?.revenue ?? 0,        // en cents
            todayRevenue: s?.today ?? 0,     // en cents
            unitsSold: s?.unitsSold ?? 0,
            orderCount: s?.orders.length ?? 0,
            toShip: s?.toShip.length ?? 0,
        });
    } catch (e) {
        return serverError(res, e);
    }
});

// ---------- Commandes reçues (payées) ----------
vendorRouter.get("/api/vendor/orders", vendorOnly, async (req, res) => {
    try {
        const orders = await Order.find({ status: "paid", "items.vendorId": req.user._id })
            .sort({ createdAt: -1 }).limit(100).lean();
        return res.json(orders.map((o) => forVendor(o, req.user._id)));
    } catch (e) {
        return serverError(res, e);
    }
});

// ---------- Changer le statut de MES articles dans une commande ----------
vendorRouter.patch("/api/vendor/orders/:id", vendorOnly, validateObjectId, async (req, res) => {
    try {
        const { status } = req.body;
        if (!FULFILLMENT_STATUSES.includes(status)) return res.status(400).json({ msg: "Statut invalide." });
        const order = await Order.findOne({ _id: req.params.id, status: "paid", "items.vendorId": req.user._id });
        if (!order) return notFound(res, "Commande introuvable.");
        for (const item of order.items) {
            if (String(item.vendorId) === String(req.user._id)) {
                item.fulfillment = status;
                if (status === "delivered" && !item.deliveredAt) item.deliveredAt = new Date();
            }
        }
        await order.save();

        // Livré → le vendeur est payé (Stripe Connect). Un échec de virement ne bloque pas le changement de statut :
        // il sera retenté quand le vendeur rouvrira « Mes gains » ou terminera son inscription Stripe.
        let payout = null;
        if (status === "delivered") {
            try { payout = await payVendorForOrder(order._id, req.user._id); }
            catch (e) { console.error("Versement échoué", order._id, e.message); payout = { skipped: "transfer_failed" }; }
        }
        const fresh = await Order.findById(order._id).lean();
        return res.json({ ...forVendor(fresh, req.user._id), payout });
    } catch (e) {
        return serverError(res, e);
    }
});
