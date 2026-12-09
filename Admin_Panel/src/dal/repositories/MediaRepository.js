import { isLocalImage } from '../../domain/validators';

const UPLOAD_TIMEOUT_MS = 60_000; // une photo peut prendre du temps sur une connexion lente

export class MediaRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  /** Envoie un fichier ; le serveur le convertit en WebP et renvoie son chemin /uploads/… */
  async upload(file) {
    const form = new FormData();
    form.append('image', file);
    const { url } = await this.#http.post('/api/uploads', form, { timeoutMs: UPLOAD_TIMEOUT_MS });
    return url;
  }

  /** Supprime une image téléversée devenue inutile. Les URL Internet sont ignorées. */
  async remove(url) {
    if (!isLocalImage(url)) return;
    await this.#http.delete(`/api/uploads/${encodeURIComponent(url.split('/').pop())}`);
  }
}
