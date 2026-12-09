import { AppEvents, EventBus } from './bll/EventBus';
import { AuthService } from './bll/services/AuthService';
import { MediaService } from './bll/services/MediaService';
import { LiveService } from './bll/services/LiveService';
import { NotificationService } from './bll/services/NotificationService';
import { createAppStore } from './bll/store/createAppStore';
import { authActions } from './bll/store/slices/authSlice';
import { HttpClient } from './dal/HttpClient';
import { SessionTokenStorage } from './dal/SessionTokenStorage';
import { AdminRepository } from './dal/repositories/AdminRepository';
import { AuthRepository } from './dal/repositories/AuthRepository';
import { BannerRepository } from './dal/repositories/BannerRepository';
import { CategoryRepository } from './dal/repositories/CategoryRepository';
import { MediaRepository } from './dal/repositories/MediaRepository';
import { ProductRepository } from './dal/repositories/ProductRepository';
import { SubCategoryRepository } from './dal/repositories/SubCategoryRepository';

/**
 * Racine de composition : le SEUL endroit qui crée les objets et les relie entre eux.
 * Pour changer une implémentation (ex. stockage, client HTTP de test), on ne modifie que ce fichier.
 */
export function createContainer() {
  const events = new EventBus();
  const tokenStorage = new SessionTokenStorage();

  const http = new HttpClient({
    baseUrl: process.env.API_BASE_URL,
    getToken: () => tokenStorage.get()?.token ?? null,
    onUnauthorized: () => events.emit(AppEvents.SESSION_EXPIRED),
  });

  const services = Object.freeze({
    auth: new AuthService(new AuthRepository(http), tokenStorage),
    banners: new BannerRepository(http),
    categories: new CategoryRepository(http),
    subCategories: new SubCategoryRepository(http),
    products: new ProductRepository(http),
    media: new MediaService(new MediaRepository(http)),
    notifier: new NotificationService(events),
    admin: new AdminRepository(http),
    live: new LiveService(events, { baseUrl: process.env.API_BASE_URL ?? '', getToken: () => tokenStorage.get()?.token ?? null }),
  });

  const store = createAppStore(services);

  events.on(AppEvents.SESSION_EXPIRED, () => {
    if (!store.getState().auth.user) return; // plusieurs requêtes en 401 : une seule déconnexion
    services.live.stop();
    services.auth.signOut();
    store.dispatch(authActions.sessionExpired());
  });

  return { store, services };
}
