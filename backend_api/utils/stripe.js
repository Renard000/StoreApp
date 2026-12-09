import Stripe from "stripe";

const STRIPE_SECRET_KEY = process.env.STRIPE_SECRET_KEY;
if (!STRIPE_SECRET_KEY) throw new Error("STRIPE_SECRET_KEY manquant dans le fichier .env");

/** Client Stripe unique. La clé SECRÈTE ne quitte jamais le serveur. */
export const stripe = new Stripe(STRIPE_SECRET_KEY);

export const CURRENCY = "cad";
