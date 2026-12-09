import { User } from '../../domain/User';

export class AuthRepository {
  #http;

  constructor(http) {
    this.#http = http;
  }

  async signIn(email, password) {
    const json = await this.#http.post('/api/signin', { email, password });
    return { token: json.token, user: User.fromApi(json.user).toJSON() };
  }
}
