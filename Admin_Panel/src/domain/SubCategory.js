import { Entity } from './Entity';
import { imageError, imageValue, text } from './validators';

export class SubCategory extends Entity {
  constructor({ id = null, categoryId = '', categoryName = '', name = '', image = '' } = {}) {
    super(id);
    this.categoryId = text(categoryId);
    this.categoryName = text(categoryName);
    this.name = text(name);
    this.image = imageValue(image);
  }

  static fromApi(json) {
    return new SubCategory({
      id: json._id,
      categoryId: json.categoryId,
      categoryName: json.categoryName,
      name: json.subCategoryName,
      image: json.image,
    });
  }

  validate() {
    const errors = {};
    if (!this.categoryId) errors.categoryId = 'Choisissez une catégorie.';
    if (this.name.length < 2) errors.name = 'Le nom doit contenir au moins 2 caractères.';
    const imageErr = imageError(this.image);
    if (imageErr) errors.image = imageErr;
    return errors;
  }

  toApi() {
    return { categoryId: this.categoryId, subCategoryName: this.name, image: this.image };
  }
}
