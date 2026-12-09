import { Entity } from './Entity';
import { imageError, imageValue } from './validators';

export class Banner extends Entity {
  /** @param {{ image: string | File }} values  URL, image téléversée ou fichier à envoyer */
  constructor({ id = null, image = '', createdAt = null } = {}) {
    super(id);
    this.image = imageValue(image);
    this.createdAt = createdAt;
  }

  static fromApi(json) {
    return new Banner({ id: json._id, image: json.image, createdAt: json.createdAt ?? null });
  }

  validate() {
    const error = imageError(this.image, 'Ajoutez une image.');
    return error ? { image: error } : {};
  }

  toApi() {
    return { image: this.image };
  }
}
