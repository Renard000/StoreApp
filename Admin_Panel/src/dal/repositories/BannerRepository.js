import { Banner } from '../../domain/Banner';

export class BannerRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  async getAll(signal) {
    const list = await this.#http.get('/api/banners', { signal });
    return list.map((json) => Banner.fromApi(json).toJSON());
  }

  /** @param {Banner} banner */
  async create(banner) {
    const json = await this.#http.post('/api/banners', banner.toApi());
    return Banner.fromApi(json).toJSON();
  }

  /** @param {Banner} banner */
  async update(id, banner) {
    const json = await this.#http.patch(`/api/banners/${encodeURIComponent(id)}`, banner.toApi());
    return Banner.fromApi(json).toJSON();
  }

  async remove(id) {
    await this.#http.delete(`/api/banners/${encodeURIComponent(id)}`);
  }
}
