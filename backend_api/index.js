import "dotenv/config"; // doit rester la PREMIÈRE ligne : les routes lisent process.env à l'import
import express from "express";
import mongoose from "mongoose";
import { Order } from "./Models/order.js";
import { authRouter } from "./Routes/auth.js";
import { bannerRouter } from "./Routes/banner.js";
import { categoryRouter } from "./Routes/category.js";
import { subCategoryRouter } from "./Routes/sub_category.js";
import { productRouter } from "./Routes/product.js";
import { productReviewRouter } from "./Routes/product_review.js";
import { uploadRouter } from "./Routes/upload.js";
import { orderRouter, stripeWebhook } from "./Routes/order.js";
import { userRouter } from "./Routes/user.js";
import { vendorRouter } from "./Routes/vendor.js";
import { chatRouter } from "./Routes/chat.js";
import { payoutsRouter } from "./Routes/payouts.js";
import { refundsRouter } from "./Routes/refunds.js";
import { notificationsRouter } from "./Routes/notifications.js";
import { applicationsRouter } from "./Routes/applications.js";
import { adminRouter } from "./Routes/admin.js";
import { insightsRouter } from "./Routes/insights.js";
import { verificationRouter } from "./Routes/verification.js";
import { accountRouter } from "./Routes/account.js";
import { User } from "./Models/User.js";
import { UPLOADS_DIR, ensureUploadsDir } from "./utils/uploads.js";

// ---------- Configuration (tout vient du fichier .env) ----------

const PORT = Number(process.env.PORT) || 3000;
const HOST = process.env.HOST || "127.0.0.1";
const MONGODB_URI = process.env.MONGODB_URI;
if (!MONGODB_URI) throw new Error("MONGODB_URI manquant dans le fichier .env");

// ---------- Application ----------

const app = express();
app.disable("x-powered-by");

// Webhook Stripe AVANT express.json() : sa signature se vérifie sur le corps brut, non transformé.
app.post("/api/stripe/webhook", express.raw({ type: "application/json" }), stripeWebhook);

app.use(express.json({ limit: "100kb" }));

// Images téléversées. Leur nom est unique et ne change jamais : le navigateur et l'app
// peuvent les garder en cache 1 an sans jamais redemander (« immutable »).
app.use("/uploads", express.static(UPLOADS_DIR, { maxAge: "365d", immutable: true, index: false }));

app.use(authRouter);
app.use(uploadRouter);
app.use(bannerRouter);
app.use(categoryRouter);
app.use(subCategoryRouter);
app.use(productRouter);
app.use(productReviewRouter);
app.use(orderRouter);
app.use(userRouter);
app.use(vendorRouter);
app.use(chatRouter);
app.use(payoutsRouter);
app.use(refundsRouter);
app.use(notificationsRouter);
app.use(applicationsRouter);
app.use(adminRouter);
app.use(insightsRouter);
app.use(verificationRouter);
app.use(accountRouter);

app.use((req, res) => res.status(404).json({ msg: "Route introuvable." }));

app.use((err, req, res, _next) => {
    if (err.type === "entity.parse.failed") return res.status(400).json({ msg: "JSON invalide." });
    console.error(err);
    return res.status(500).json({ msg: "Erreur du serveur. Réessayez plus tard." });
});

// ---------- Démarrage : dossier d'images, base de données, puis serveur ----------

try {
    await ensureUploadsDir();
    await mongoose.connect(MONGODB_URI);
    // Comptes créés AVANT la vérification du courriel : considérés comme vérifiés (personne n'est bloqué).
    await User.updateMany({ emailVerified: { $exists: false } }, { $set: { emailVerified: true } });
    // Anciennes commandes dont les lignes n'avaient pas d'identifiant : on leur en donne un (une seule fois).
    const sansId = await Order.collection.find({ "items._id": { $exists: false } }).toArray();
    for (const o of sansId) {
        const items = o.items.map((i) => (i._id ? i : { _id: new mongoose.Types.ObjectId(), ...i }));
        await Order.collection.updateOne({ _id: o._id }, { $set: { items } });
    }
    if (sansId.length) console.log(`${sansId.length} commande(s) mises à jour : identifiant ajouté aux articles.`);
    console.log("MongoDB connecté");
    app.listen(PORT, HOST, () => console.log(`Serveur démarré sur http://${HOST}:${PORT}`));
} catch (e) {
    console.error("Démarrage impossible :", e.message);
    process.exit(1);
}
