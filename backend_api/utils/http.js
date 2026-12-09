import mongoose from "mongoose";

/** Réponse 500 générique : le détail reste dans les journaux du serveur. */
export function serverError(res, e) {
    console.error(e);
    return res.status(500).json({ msg: "Erreur du serveur. Réessayez plus tard." });
}

/** Traduit les erreurs Mongoose courantes en réponses HTTP claires. */
export function handleError(res, e, duplicateMsg = "Cet élément existe déjà.") {
    if (e.name === "ValidationError") {
        const firstMessage = Object.values(e.errors)[0]?.message;
        return res.status(400).json({ msg: firstMessage ?? "Données invalides." });
    }
    if (e.name === "CastError") {
        return res.status(400).json({ msg: "Identifiant invalide." });
    }
    if (e.code === 11000) {
        return res.status(409).json({ msg: duplicateMsg });
    }
    return serverError(res, e);
}

/** Refuse tout de suite un :id qui n'est pas un ObjectId MongoDB. */
export function validateObjectId(req, res, next) {
    return mongoose.isValidObjectId(req.params.id)
        ? next()
        : res.status(400).json({ msg: "Identifiant invalide." });
}

export const notFound = (res, msg) => res.status(404).json({ msg });
