import { Entity } from './Entity';
import { imageError, imageValue, text } from './validators';

export class Category extends Entity {
  constructor({ id = null, name = '', image = '', banner = '', createdAt = null } = {}) {
    super(id);
    this.name = text(name);
    this.image = imageValue(image);
    this.banner = imageValue(banner);
    this.createdAt = createdAt;
  }

  static fromApi(json) {
    return new Category({
      id: json._id,
      name: json.name,
      image: json.image,
      banner: json.banner,
      createdAt: json.createdAt ?? null,
    });
  }

  validate() {
    const errors = {};
    if (this.name.length < 2) errors.name = 'Le nom doit contenir au moins 2 caractères.';
    const imageErr = imageError(this.image, "Ajoutez l'icône de la catégorie.");
    if (imageErr) errors.image = imageErr;
    const bannerErr = imageError(this.banner, 'Ajoutez la bannière de la catégorie.');
    if (bannerErr) errors.banner = bannerErr;
    return errors;
  }

  toApi() {
    return { name: this.name, image: this.image, banner: this.banner };
  }
}
