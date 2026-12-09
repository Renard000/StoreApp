import { createListenerMiddleware, isAnyOf } from '@reduxjs/toolkit';
import { banners, categories, subCategories } from './slices/catalogSlices';
import { createProduct, deleteProduct, toggleProductFlag, updateProduct } from './slices/productsSlice';

/**
 * Observateur du store : réagit aux actions terminées pour afficher un message.
 * Les composants n'ont donc pas à gérer les notifications eux-mêmes (responsabilité unique).
 */
export function createNotificationListener(notifier) {
  const listener = createListenerMiddleware();

  const LABELS = [
    [banners, 'Bannière ajoutée.', 'Bannière modifiée.', 'Bannière supprimée.'],
    [categories, 'Catégorie ajoutée.', 'Catégorie modifiée.', 'Catégorie supprimée.'],
    [subCategories, 'Sous-catégorie ajoutée.', 'Sous-catégorie modifiée.', 'Sous-catégorie supprimée.'],
  ];
  const crudThunks = LABELS.flatMap(([slice]) => [slice.thunks.create, slice.thunks.update, slice.thunks.remove]);

  const successMessages = new Map([
    ...LABELS.flatMap(([slice, created, updated, removed]) => [
      [slice.thunks.create.fulfilled.type, created],
      [slice.thunks.update.fulfilled.type, updated],
      [slice.thunks.remove.fulfilled.type, removed],
    ]),
    [createProduct.fulfilled.type, 'Produit ajouté.'],
    [updateProduct.fulfilled.type, 'Produit modifié.'],
    [deleteProduct.fulfilled.type, 'Produit supprimé.'],
    [toggleProductFlag.fulfilled.type, 'Produit mis à jour.'],
  ]);

  listener.startListening({
    predicate: (action) => successMessages.has(action.type),
    effect: (action) => notifier.success(successMessages.get(action.type)),
  });

  listener.startListening({
    matcher: isAnyOf(
      ...crudThunks.map((thunk) => thunk.rejected),
      createProduct.rejected,
      updateProduct.rejected,
      deleteProduct.rejected,
      toggleProductFlag.rejected,
    ),
    effect: (action) => notifier.error(action.error.message ?? 'Une erreur est survenue.'),
  });

  return listener;
}
