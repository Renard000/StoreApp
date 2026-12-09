/**
 * Classe de base des entités métier.
 * Chaque entité sait se valider et se convertir en objet simple (sérialisable pour Redux).
 */
export class Entity {
  constructor(id = null) {
    this.id = id;
  }

  /** À redéfinir : retourne { champ: message }. Un objet vide signifie « valide ». */
  validate() {
    return {};
  }

  get isValid() {
    return Object.keys(this.validate()).length === 0;
  }

  /** Objet simple : Redux ne doit stocker que des données sérialisables, pas des instances. */
  toJSON() {
    return { ...this };
  }
}
