import express from "express";
import mongoose from "mongoose";
import { Notification } from "../Models/notification.js";
import { requireAuth } from "../middleware/auth.js";
import { serverError } from "../utils/http.js";

export const notificationsRouter = express.Router();

notificationsRouter.get("/api/notifications", requireAuth, async (req, res) => {
    try {
        return res.json(await Notification.find({ userId: req.user._id }).sort({ createdAt: -1 }).limit(100).lean());
    } catch (e) {
        return serverError(res, e);
    }
});

notificationsRouter.get("/api/notifications/unread", requireAuth, async (req, res) => {
    try {
        return res.json({ count: await Notification.countDocuments({ userId: req.user._id, read: false }) });
    } catch (e) {
        return serverError(res, e);
    }
});

// { ids: [...] } pour certaines, rien pour toutes.
notificationsRouter.post("/api/notifications/read", requireAuth, async (req, res) => {
    try {
        const filter = { userId: req.user._id, read: false };
        if (Array.isArray(req.body?.ids)) filter._id = { $in: req.body.ids.filter((id) => mongoose.isValidObjectId(id)) };
        await Notification.updateMany(filter, { $set: { read: true } });
        return res.json({ ok: true });
    } catch (e) {
        return serverError(res, e);
    }
});
