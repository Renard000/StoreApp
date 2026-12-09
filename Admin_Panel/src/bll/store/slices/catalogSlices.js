import { Banner } from '../../../domain/Banner';
import { Category } from '../../../domain/Category';
import { SubCategory } from '../../../domain/SubCategory';
import { createCollectionSlice } from '../createCollectionSlice';
import { validated } from '../validated';

const byNewest = (a, b) => String(b.createdAt ?? '').localeCompare(String(a.createdAt ?? ''));
const byName = (a, b) => a.name.localeCompare(b.name, 'fr', { sensitivity: 'base' });

/**
 * Création et modification suivent toujours les mêmes étapes :
 * 1. valider (fichiers compris) AVANT tout envoi ; 2. envoyer les fichiers ; 3. enregistrer.
 */
const saver = (EntityClass, imageFields, persist) => (services, values) => {
  validated(new EntityClass(values));
  return services.media.saveWithUploads(values, imageFields, (resolved) => persist(services, new EntityClass(resolved)));
};

export const banners = createCollectionSlice({
  name: 'banners',
  fetchAll: (s, _params, signal) => s.banners.getAll(signal),
  createOne: saver(Banner, ['image'], (s, banner) => s.banners.create(banner)),
  updateOne: (s, { id, values }) => saver(Banner, ['image'], (svc, banner) => svc.banners.update(id, banner))(s, values),
  removeOne: (s, id) => s.banners.remove(id),
  sortComparer: byNewest,
});

export const categories = createCollectionSlice({
  name: 'categories',
  fetchAll: (s, _params, signal) => s.categories.getAll(signal),
  createOne: saver(Category, ['image', 'banner'], (s, category) => s.categories.create(category)),
  updateOne: (s, { id, values }) => saver(Category, ['image', 'banner'], (svc, category) => svc.categories.update(id, category))(s, values),
  removeOne: (s, id) => s.categories.remove(id),
  sortComparer: byName,
});

export const subCategories = createCollectionSlice({
  name: 'subCategories',
  fetchAll: (s, { categoryName }, signal) => s.subCategories.getByCategory(categoryName, signal),
  createOne: saver(SubCategory, ['image'], (s, sub) => s.subCategories.create(sub)),
  updateOne: (s, { id, values }) => saver(SubCategory, ['image'], (svc, sub) => svc.subCategories.update(id, sub))(s, values),
  removeOne: (s, id) => s.subCategories.remove(id),
  sortComparer: byName,
});
