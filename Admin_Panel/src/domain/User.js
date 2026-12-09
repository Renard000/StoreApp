import { Entity } from './Entity';
import { text } from './validators';

export class User extends Entity {
  constructor({ id = null, fullName = '', email = '', role = 'buyer' } = {}) {
    super(id);
    this.fullName = text(fullName);
    this.email = text(email);
    this.role = role;
  }

  static fromApi(json) {
    return new User({ id: json._id, fullName: json.fullName, email: json.email, role: json.role });
  }

  get isAdmin() {
    return this.role === 'admin';
  }
}
