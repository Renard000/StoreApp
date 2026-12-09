import { Entity } from './Entity';
import { imageError, imageValue, isFile, text } from './validators';

export const MAX_PRODUCT_IMAGES = 8;

export class Product extends Entity {
  constructor({
    id = null,
    name = '',
    price = '',
    quantity = '',
    description = '',
    category = '',
    subCategory = '',
    images = [],
    popular = false,
    recommend = false,
    createdAt = null,
  } = {}) {
    super(id);
    this.name = text(name);
    this.price = price;
    this.quantity = quantity;
    this.description = text(description);
    this.category = text(category);
    this.subCategory = text(subCategory);
    // Mélange possible d'URL, d'images téléversées et de fichiers à envoyer.
    this.images = (Array.isArray(images) ? images : []).map(imageValue).filter((v) => isFile(v) || v !== '');
    this.popular = Boolean(popular);
    this.recommend = Boolean(recommend);
    this.createdAt = createdAt;
  }

  static fromApi(json) {
    return new Product({
      id: json._id,
      name: json.productName,
      price: json.productPrice,
      quantity: json.quantity,
      description: json.description,
      category: json.category,
      subCategory: json.subCategory,
      images: json.images,
      popular: json.popular,
      recommend: json.recommend,
      createdAt: json.createdAt ?? null,
    });
  }

  validate() {
    const errors = {};
    const price = Number(this.price);
    const quantity = Number(this.quantity);

    if (this.name.length < 2) errors.name = 'Le nom doit contenir au moins 2 caractères.';
    if (text(this.price) === '' || !Number.isFinite(price) || price < 0) {
      errors.price = 'Entrez un prix valide (0 ou plus).';
    }
    if (text(this.quantity) === '' || !Number.isInteger(quantity) || quantity < 0) {
      errors.quantity = 'Entrez une quantité entière (0 ou plus).';
    }
    if (this.description.length < 10) {
      errors.description = 'La description doit contenir au moins 10 caractères.';
    }
    if (!this.category) errors.category = 'Choisissez une catégorie.';
    if (!this.subCategory) errors.subCategory = 'Choisissez une sous-catégorie.';

    if (this.images.length === 0) errors.images = 'Ajoutez au moins une image.';
    else if (this.images.length > MAX_PRODUCT_IMAGES) errors.images = `${MAX_PRODUCT_IMAGES} images maximum.`;
    else {
      const firstError = this.images.map((image) => imageError(image)).find(Boolean);
      if (firstError) errors.images = firstError;
    }
    return errors;
  }

  toApi() {
    return {
      productName: this.name,
      productPrice: Number(this.price),
      quantity: Number(this.quantity),
      description: this.description,
      category: this.category,
      subCategory: this.subCategory,
      images: this.images,
    };
  }
}
