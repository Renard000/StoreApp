import { Entity } from './Entity';
import { isEmail, text } from './validators';

/** Données du formulaire de connexion. */
export class Credentials extends Entity {
  constructor({ email = '', password = '' } = {}) {
    super(null);
    this.email = text(email).toLowerCase();
    this.password = password ?? '';
  }

  validate() {
    const errors = {};
    if (!isEmail(this.email)) errors.email = 'Entrez un courriel valide.';
    if (!this.password) errors.password = 'Entrez votre mot de passe.';
    return errors;
  }
}
