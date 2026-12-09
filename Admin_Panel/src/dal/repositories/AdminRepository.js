/** Toutes les routes /api/admin/* (gestion de la marketplace). Une méthode = une route. */
export class AdminRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  overview = (o) => this.#http.get('/api/admin/overview', o);

  // Utilisateurs
  users = (query, o) => this.#http.get('/api/admin/users', { ...o, query });
  user = (id, o) => this.#http.get(`/api/admin/users/${id}`, o);
  updateUser = (id, body) => this.#http.patch(`/api/admin/users/${id}`, body);
  notifyUser = (id, body) => this.#http.post(`/api/admin/users/${id}/notify`, body);
  insights = (id, o) => this.#http.get(`/api/admin/users/${id}/insights`, o);
  recommend = (id, body) => this.#http.post(`/api/admin/users/${id}/recommend`, body);

  // Tendances & carte
  trends = (days, o) => this.#http.get('/api/admin/trends', { ...o, query: { days } });
  map = (o) => this.#http.get('/api/admin/map', o);
  geocodeMissing = () => this.#http.post('/api/admin/map/geocode', {});

  // Dossiers vendeur
  applications = (status, o) => this.#http.get('/api/admin/applications', { ...o, query: { status } });
  application = (id, o) => this.#http.get(`/api/admin/applications/${id}`, o);
  reviewApplication = (id, body) => this.#http.post(`/api/admin/applications/${id}/review`, body);

  // Remboursements & commandes
  refunds = (status, o) => this.#http.get('/api/admin/refunds', { ...o, query: { status } });
  decideRefund = (id, body) => this.#http.post(`/api/admin/refunds/${id}/decide`, body);
  orders = (query, o) => this.#http.get('/api/admin/orders', { ...o, query });
  refundOrder = (id, body) => this.#http.post(`/api/admin/orders/${id}/refund`, body);

  // Notifications de l'admin (cloche)
  notifications = (o) => this.#http.get('/api/notifications', o);
  markNotificationsRead = (ids) => this.#http.post('/api/notifications/read', ids ? { ids } : {});

  // Suppressions de compte
  deletions = (status, o) => this.#http.get('/api/admin/deletions', { ...o, query: { status } });
  decideDeletion = (id, body) => this.#http.post(`/api/admin/deletions/${id}`, body);

  // Modération
  moderationQueue = (status, o) => this.#http.get('/api/admin/products', { ...o, query: { moderation: status } });
  moderate = (id, body) => this.#http.post(`/api/admin/products/${id}/moderate`, body);
}
