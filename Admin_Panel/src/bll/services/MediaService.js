import { isFile } from '../../domain/validators';

/**
 * Envoie les fichiers choisis AU MOMENT de l'enregistrement (pas à la sélection) :
 * un formulaire annulé n'envoie donc rien au serveur.
 * Si l'enregistrement échoue après l'envoi, les images envoyées sont supprimées :
 * aucun fichier orphelin ne reste sur le disque du serveur.
 */
export class MediaService {
  #repository;

  constructor(repository) {
    this.#repository = repository;
  }

  /**
   * @param {object} values  valeurs du formulaire (peuvent contenir des File)
   * @param {string[]} fields  champs qui contiennent une image ou une liste d'images
   * @param {(resolved: object) => Promise<any>} save  enregistrement avec les chemins des images
   */
  async saveWithUploads(values, fields, save) {
    const uploaded = [];
    const resolve = async (item) => {
      if (!isFile(item)) return item;
      const url = await this.#repository.upload(item);
      uploaded.push(url);
      return url;
    };

    try {
      const resolved = { ...values };
      for (const field of fields) {
        const value = values[field];
        // Plusieurs images d'un produit : envoyées en parallèle.
        resolved[field] = Array.isArray(value) ? await Promise.all(value.map(resolve)) : await resolve(value);
      }
      return await save(resolved);
    } catch (error) {
      await Promise.allSettled(uploaded.map((url) => this.#repository.remove(url)));
      throw error;
    }
  }
}
