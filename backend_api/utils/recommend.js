import mongoose from "mongoose";
import { Activity } from "../Models/activity.js";
import { Order } from "../Models/order.js";
import { Product } from "../Models/product.js";

/**
 * ALGORITHME DE RECOMMANDATION (hybride, expliquable)
 *
 * 1. Profil d'intérêt (filtrage par contenu) : chaque action pèse selon son intention
 *    (recherche 1, catégorie 0,5, consultation 1, favori 3, panier 3, achat 5) et perd la moitié
 *    de son poids tous les 14 jours (les goûts changent). On obtient un score par catégorie et sous-catégorie.
 * 2. Filtrage collaboratif « article-article » : les clients qui ont regardé / acheté les mêmes produits
 *    que lui ont aussi regardé / acheté… (co-occurrences sur 90 jours).
 * 3. Correspondance avec ses recherches récentes (mots du nom du produit).
 * 4. Popularité récente (achats sur 30 jours), pour départager et pour les nouveaux clients (démarrage à froid).
 *
 * score = 0,45 × intérêt + 0,30 × co-occurrence + 0,15 × recherche + 0,10 × popularité (chaque terme normalisé 0–1)
 * On exclut ce qu'il a déjà acheté, ses propres produits, les ruptures et les produits non approuvés.
 * Chaque recommandation garde sa raison principale (affichée à l'admin et au client).
 */
const WEIGHTS = { search: 1, browse: 0.5, view: 1, favorite: 3, add_to_cart: 3, purchase: 5 };
const HALF_LIFE_DAYS = 14;
const DAY = 24 * 3600 * 1000;
export const VISIBLE = { "moderation.status": { $nin: ["pending", "rejected"] } };

const decay = (at) => Math.pow(0.5, (Date.now() - new Date(at).getTime()) / DAY / HALF_LIFE_DAYS);
const words = (s) => (s ?? "").toLowerCase().normalize("NFD").replace(/[̀-ͯ]/g, "").split(/[^a-z0-9]+/).filter((w) => w.length > 2);
function normalize(map) {
    const max = Math.max(0, ...map.values());
    return (key) => (max > 0 ? (map.get(key) ?? 0) / max : 0);
}

/** Profil d'un client : intérêts, recherches, activité récente. */
export async function buildProfile(userId) {
    const uid = new mongoose.Types.ObjectId(String(userId));
    const since = new Date(Date.now() - 90 * DAY);
    const events = await Activity.find({ userId: uid, at: { $gte: since } }).sort({ at: -1 }).limit(1500).lean();

    // Compléter les catégories manquantes à partir des produits.
    const missingIds = [...new Set(events.filter((e) => e.productId && !e.category).map((e) => String(e.productId)))];
    const cats = new Map((await Product.find({ _id: { $in: missingIds } }).select("category subCategory").lean()).map((p) => [String(p._id), p]));

    const categories = new Map(), subCategories = new Map(), seeds = new Map(), searches = new Map();
    const counts = Object.fromEntries(Object.keys(WEIGHTS).map((k) => [k, 0]));
    for (const e of events) {
        counts[e.type] = (counts[e.type] ?? 0) + 1;
        const w = (WEIGHTS[e.type] ?? 1) * decay(e.at);
        const p = e.productId ? cats.get(String(e.productId)) : null;
        const category = e.category || p?.category;
        const sub = e.subCategory || p?.subCategory;
        if (category) categories.set(category, (categories.get(category) ?? 0) + w);
        if (sub) subCategories.set(sub, (subCategories.get(sub) ?? 0) + w);
        if (e.productId && e.type !== "search") seeds.set(String(e.productId), (seeds.get(String(e.productId)) ?? 0) + w);
        if (e.type === "search" && e.query) searches.set(e.query.toLowerCase(), (searches.get(e.query.toLowerCase()) ?? 0) + w);
    }
    const top = (m, n) => [...m.entries()].sort((a, b) => b[1] - a[1]).slice(0, n).map(([name, score]) => ({ name, score: Math.round(score * 100) / 100 }));
    return {
        counts,
        topCategories: top(categories, 6),
        topSubCategories: top(subCategories, 6),
        topSearches: top(searches, 10),
        recent: events.slice(0, 30).map((e) => ({ type: e.type, query: e.query, category: e.category, productId: e.productId, at: e.at })),
        _maps: { categories, subCategories, seeds, searches },
    };
}

const cache = new Map(); // userId → { at, value }

/** Recommandations pour un client (12 par défaut), chacune avec sa raison. */
export async function recommendFor(userId, limit = 12, { fresh = false } = {}) {
    const key = String(userId ?? "anonymous");
    const hit = cache.get(key);
    if (!fresh && hit && Date.now() - hit.at < 5 * 60 * 1000) return hit.value.slice(0, limit);

    const popularity = await popularityMap();
    if (!userId) return coldStart(popularity, limit);

    const profile = await buildProfile(userId);
    const { categories, subCategories, seeds, searches } = profile._maps;
    if (categories.size === 0 && seeds.size === 0) return coldStart(popularity, limit, userId);

    // Déjà achetés : exclus.
    const bought = new Set((await Order.find({ buyerId: userId, status: "paid" }).select("items.productId").lean())
        .flatMap((o) => o.items.map((i) => String(i.productId))));

    // 2. Co-occurrences : autres clients ayant interagi avec les mêmes produits.
    const seedIds = [...seeds.keys()].slice(0, 50).map((id) => new mongoose.Types.ObjectId(id));
    const cooc = new Map();
    if (seedIds.length) {
        const neighbours = await Activity.distinct("userId", {
            productId: { $in: seedIds }, type: { $in: ["view", "add_to_cart", "purchase", "favorite"] },
            userId: { $ne: new mongoose.Types.ObjectId(String(userId)) }, at: { $gte: new Date(Date.now() - 90 * DAY) },
        });
        if (neighbours.length) {
            const rows = await Activity.aggregate([
                { $match: { userId: { $in: neighbours.slice(0, 300) }, productId: { $ne: null }, type: { $in: ["view", "add_to_cart", "purchase", "favorite"] } } },
                { $group: { _id: "$productId", w: { $sum: { $switch: { branches: [
                    { case: { $eq: ["$type", "purchase"] }, then: 5 },
                    { case: { $in: ["$type", ["add_to_cart", "favorite"]] }, then: 3 },
                ], default: 1 } } } } },
                { $sort: { w: -1 } }, { $limit: 200 },
            ]);
            rows.forEach((r) => { if (!seeds.has(String(r._id))) cooc.set(String(r._id), r.w); });
        }
    }

    // Candidats : catégories préférées + co-occurrences + populaires.
    const topCats = [...categories.entries()].sort((a, b) => b[1] - a[1]).slice(0, 5).map(([c]) => c);
    const candidates = await Product.find({
        ...VISIBLE, quantity: { $gt: 0 }, vendorId: { $ne: userId },
        $or: [
            { category: { $in: topCats } },
            { _id: { $in: [...cooc.keys()].map((id) => new mongoose.Types.ObjectId(id)) } },
            { _id: { $in: [...popularity.keys()].slice(0, 50).map((id) => new mongoose.Types.ObjectId(id)) } },
        ],
    }).limit(400).lean();

    const interest = new Map(candidates.map((p) => [String(p._id), (categories.get(p.category) ?? 0) + 0.5 * (subCategories.get(p.subCategory) ?? 0)]));
    const searchWords = new Map();
    for (const [q, w] of searches) for (const word of words(q)) searchWords.set(word, (searchWords.get(word) ?? 0) + w);
    const textMatch = new Map(candidates.map((p) => [String(p._id), words(p.productName).reduce((s, w) => s + (searchWords.get(w) ?? 0), 0)]));

    const nInterest = normalize(interest), nCooc = normalize(cooc), nText = normalize(textMatch), nPop = normalize(popularity);
    const topSearch = [...searches.entries()].sort((a, b) => b[1] - a[1])[0]?.[0];

    const scored = candidates
        .filter((p) => !bought.has(String(p._id)))
        .map((p) => {
            const id = String(p._id);
            const parts = { interest: 0.45 * nInterest(id), cooc: 0.30 * nCooc(id), search: 0.15 * nText(id), popular: 0.10 * nPop(id) };
            const main = Object.entries(parts).sort((a, b) => b[1] - a[1])[0][0];
            const reason = {
                interest: `Vous regardez souvent « ${p.subCategory || p.category} »`,
                cooc: "Les clients aux goûts similaires l'ont aimé",
                search: `Correspond à votre recherche « ${topSearch ?? p.category} »`,
                popular: "Populaire en ce moment",
            }[main];
            const score = parts.interest + parts.cooc + parts.search + parts.popular;
            return { product: p, score: Math.round(score * 1000) / 1000, reason, parts };
        })
        .filter((r) => r.score > 0)
        .sort((a, b) => b.score - a.score);

    // Diversité : au plus 4 produits d'une même sous-catégorie.
    const perSub = new Map();
    const result = [];
    for (const r of scored) {
        const k = r.product.subCategory;
        if ((perSub.get(k) ?? 0) >= 4) continue;
        perSub.set(k, (perSub.get(k) ?? 0) + 1);
        result.push(r);
        if (result.length >= 30) break;
    }
    const value = result.length ? result : await coldStart(popularity, 30, userId);
    cache.set(key, { at: Date.now(), value });
    return value.slice(0, limit);
}

async function popularityMap() {
    const rows = await Activity.aggregate([
        { $match: { type: "purchase", at: { $gte: new Date(Date.now() - 30 * DAY) } } },
        { $group: { _id: "$productId", n: { $sum: "$quantity" } } },
        { $sort: { n: -1 } }, { $limit: 200 },
    ]);
    return new Map(rows.filter((r) => r._id).map((r) => [String(r._id), r.n]));
}

/** Nouveau client : produits mis en avant par l'admin + meilleures ventes. */
async function coldStart(popularity, limit, userId = null) {
    const ids = [...popularity.keys()].map((id) => new mongoose.Types.ObjectId(id));
    const products = await Product.find({
        ...VISIBLE, quantity: { $gt: 0 },
        ...(userId ? { vendorId: { $ne: userId } } : {}),
        $or: [{ recommend: true }, { popular: true }, { _id: { $in: ids } }],
    }).limit(60).lean();
    return products
        .map((p) => ({ product: p, score: (popularity.get(String(p._id)) ?? 0) + (p.recommend ? 1000 : 0), reason: p.recommend ? "Sélection StoreApp" : "Populaire en ce moment" }))
        .sort((a, b) => b.score - a.score)
        .slice(0, limit);
}

export const invalidateRecommendations = (userId) => cache.delete(String(userId));
