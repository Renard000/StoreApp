import { combineReducers, configureStore, isAnyOf } from '@reduxjs/toolkit';
import { authActions, authInitialState, authReducer, signOut } from './slices/authSlice';
import { banners, categories, subCategories } from './slices/catalogSlices';
import { productsReducer } from './slices/productsSlice';
import { createNotificationListener } from './notificationListener';

const appReducer = combineReducers({
  auth: authReducer,
  banners: banners.reducer,
  categories: categories.reducer,
  subCategories: subCategories.reducer,
  products: productsReducer,
});

const isLogout = isAnyOf(signOut.fulfilled, authActions.sessionExpired);

/** Déconnexion : toutes les données chargées sont libérées de la mémoire. */
function rootReducer(state, action) {
  return appReducer(isLogout(action) ? { auth: state?.auth } : state, action);
}

/**
 * @param services dépendances injectées dans les thunks (repositories, services métier).
 *                 Les slices ne créent jamais eux-mêmes leurs dépendances (inversion des dépendances).
 */
export function createAppStore(services) {
  const notifications = createNotificationListener(services.notifier);

  return configureStore({
    reducer: rootReducer,
    preloadedState: { auth: { ...authInitialState, user: services.auth.restoreUser() } },
    middleware: (getDefaultMiddleware) =>
      getDefaultMiddleware({ thunk: { extraArgument: services } }).prepend(notifications.middleware),
    devTools: process.env.NODE_ENV !== 'production',
  });
}
