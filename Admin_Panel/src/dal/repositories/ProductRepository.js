import { Product } from '../../domain/Product';

export class ProductRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  /** Page de produits : on ne charge jamais tout le catalogue d'un coup. */
  async getPage({ page = 1, limit = 10, q = '' } = {}, signal) {
    const data = await this.#http.get('/api/products', { query: { page, limit, q }, signal });
    return {
      items: data.items.map((json) => Product.fromApi(json).toJSON()),
      total: data.total,
      page: data.page,
      pages: data.pages,
    };
  }

  /** @param {Product} product */
  async create(product) {
    const json = await this.#http.post('/api/products', product.toApi());
    return Product.fromApi(json).toJSON();
  }

  async updateFlags(id, flags) {
    const json = await this.#http.patch(`/api/products/${encodeURIComponent(id)}`, flags);
    return Product.fromApi(json).toJSON();
  }

  /** @param {Product} product */
  async update(id, product) {
    const json = await this.#http.patch(`/api/products/${encodeURIComponent(id)}`, product.toApi());
    return Product.fromApi(json).toJSON();
  }

  async remove(id) {
    await this.#http.delete(`/api/products/${encodeURIComponent(id)}`);
  }
}
