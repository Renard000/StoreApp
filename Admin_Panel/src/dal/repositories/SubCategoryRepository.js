import { SubCategory } from '../../domain/SubCategory';

export class SubCategoryRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  async getByCategory(categoryName, signal) {
    const list = await this.#http.get(
      `/api/categories/${encodeURIComponent(categoryName)}/subcategories`,
      { signal },
    );
    return list.map((json) => SubCategory.fromApi(json).toJSON());
  }

  /** @param {SubCategory} subCategory */
  async create(subCategory) {
    const json = await this.#http.post('/api/subcategories', subCategory.toApi());
    return SubCategory.fromApi(json).toJSON();
  }

  /** @param {SubCategory} subCategory */
  async update(id, subCategory) {
    const json = await this.#http.patch(`/api/subcategories/${encodeURIComponent(id)}`, subCategory.toApi());
    return SubCategory.fromApi(json).toJSON();
  }

  async remove(id) {
    await this.#http.delete(`/api/subcategories/${encodeURIComponent(id)}`);
  }
}
