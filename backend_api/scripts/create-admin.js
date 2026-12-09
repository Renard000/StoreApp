/*
 * Crée un compte administrateur, ou donne le rôle admin à un compte existant.
 * L'inscription publique crée toujours des acheteurs : c'est le seul moyen d'obtenir un admin.
 *
 * Utilisation (depuis backend_api/) :
 *   node scripts/create-admin.js "Nom Complet" admin@exemple.com "MotDePasse#2026"
 * Si le courriel existe déjà, le compte devient admin et le mot de passe n'est pas modifié.
 */
import "dotenv/config";
import bcrypt from "bcryptjs";
import mongoose from "mongoose";
import { PASSWORD_REGEX, User } from "../Models/User.js";

const [fullName, email, password] = process.argv.slice(2);
if (!fullName || !email || !password) {
    console.error('Utilisation : node scripts/create-admin.js "Nom" courriel "MotDePasse"');
    process.exit(1);
}
if (!PASSWORD_REGEX.test(password)) {
    console.error("Mot de passe trop faible : 8 caractères min., majuscule, minuscule, chiffre et symbole.");
    process.exit(1);
}

await mongoose.connect(process.env.MONGODB_URI);
const existing = await User.findOne({ email: email.toLowerCase() });
if (existing) {
    // Compte existant : on change seulement le rôle (et on considère le courriel vérifié).
    existing.role = "admin";
    existing.emailVerified = true;
    await existing.save();
    console.log(`Le compte ${email} est maintenant administrateur.`);
} else {
    // Nouveau compte : mot de passe haché comme à l'inscription normale.
    const hash = await bcrypt.hash(password, 12);
    await User.create({ fullName, email: email.toLowerCase(), password: hash, role: "admin", emailVerified: true });
    console.log(`Administrateur créé : ${email}`);
}
await mongoose.disconnect();
