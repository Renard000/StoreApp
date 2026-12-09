import { Category } from '../../domain/Category';

export class CategoryRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  async getAll(signal) {
    const list = await this.#http.get('/api/categories', { signal });
    return list.map((json) => Category.fromApi(json).toJSON());
  }

  /** @param {Category} category */
  async create(category) {
    const json = await this.#http.post('/api/categories', category.toApi());
    return Category.fromApi(json).toJSON();
  }

  /** @param {Category} category */
  async update(id, category) {
    const json = await this.#http.patch(`/api/categories/${encodeURIComponent(id)}`, category.toApi());
    return Category.fromApi(json).toJSON();
  }

  async remove(id) {
    await this.#http.delete(`/api/categories/${encodeURIComponent(id)}`);
  }
}
