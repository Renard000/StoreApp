// Les objets Intl sont coûteux à créer : on les crée une seule fois, puis on les réutilise.
const priceFormatter = new Intl.NumberFormat('fr-CA', { style: 'currency', currency: 'CAD' });
const dateFormatter = new Intl.DateTimeFormat('fr-CA', { dateStyle: 'medium' });
const numberFormatter = new Intl.NumberFormat('fr-CA');

export const formatPrice = (value) => priceFormatter.format(Number(value) || 0);
export const formatNumber = (value) => numberFormatter.format(Number(value) || 0);
export const formatDate = (iso) => (iso ? dateFormatter.format(new Date(iso)) : '—');

export const firstName = (fullName = '') => fullName.trim().split(/\s+/)[0] || '';
export const initials = (fullName = '') =>
  fullName.trim().split(/\s+/).slice(0, 2).map((part) => part[0]?.toUpperCase() ?? '').join('');

/** Montants du serveur exprimés en CENTS (commandes, remboursements). */
export const formatCents = (cents) => priceFormatter.format((Number(cents) || 0) / 100);
const dateTimeFormatter = new Intl.DateTimeFormat('fr-CA', { dateStyle: 'medium', timeStyle: 'short' });
export const formatDateTime = (iso) => (iso ? dateTimeFormatter.format(new Date(iso)) : '—');
export function timeAgo(iso) {
  if (!iso) return 'jamais';
  const s = Math.round((Date.now() - new Date(iso).getTime()) / 1000);
  if (s < 60) return "à l'instant";
  if (s < 3600) return `il y a ${Math.floor(s / 60)} min`;
  if (s < 86400) return `il y a ${Math.floor(s / 3600)} h`;
  return `il y a ${Math.floor(s / 86400)} j`;
}
export const mediaUrl = (ref) => (!ref ? '' : ref.startsWith('/') ? `${process.env.API_BASE_URL ?? ''}${ref}` : ref);
