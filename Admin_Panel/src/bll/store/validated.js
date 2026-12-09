/** Refuse une entité invalide avant tout appel réseau (dernière barrière côté client). */
export function validated(entity) {
  const [firstError] = Object.values(entity.validate());
  if (firstError) throw new Error(firstError);
  return entity;
}
