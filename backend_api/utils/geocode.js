import { User } from "../Models/User.js";

/**
 * Adresse → coordonnées avec OpenStreetMap (Nominatim), gratuit.
 * Règles de Nominatim respectées : 1 requête par seconde maximum, User-Agent identifiable, résultats mis en cache.
 */
const cache = new Map();
let queue = Promise.resolve();
const wait = (ms) => new Promise((r) => setTimeout(r, ms));

export function addressOf(user) {
    return [user.locality, user.city, user.state, "Canada"].map((s) => (s ?? "").trim()).filter(Boolean).join(", ");
}

export function geocode(query) {
    const key = query.toLowerCase();
    if (!key) return Promise.resolve(null);
    if (cache.has(key)) return Promise.resolve(cache.get(key));
    // File d'attente : les appels passent un par un, espacés d'au moins 1,1 s.
    const job = queue.then(async () => {
        if (cache.has(key)) return cache.get(key);
        try {
            const url = `https://nominatim.openstreetmap.org/search?format=json&limit=1&q=${encodeURIComponent(query)}`;
            const res = await fetch(url, { headers: { "User-Agent": process.env.GEOCODER_USER_AGENT || "StoreApp-course-project/1.0" } });
            const [hit] = res.ok ? await res.json() : [];
            const value = hit ? { lat: Number(hit.lat), lng: Number(hit.lon), label: hit.display_name } : null;
            cache.set(key, value);
            return value;
        } catch (e) {
            console.error("Géocodage impossible :", e.message);
            return null;
        } finally {
            await wait(1100);
        }
    });
    queue = job.catch(() => {});
    return job;
}

/** Met à jour la position d'un utilisateur à partir de son adresse de profil (en arrière-plan). */
export async function geocodeUser(userId) {
    const user = await User.findById(userId).select("city state locality").lean();
    if (!user) return null;
    const query = addressOf(user);
    if (!user.city && !user.state) return null;
    const hit = await geocode(query);
    if (!hit) return null;
    await User.updateOne({ _id: userId }, { $set: { location: { ...hit, geocodedAt: new Date() } } });
    return hit;
}
