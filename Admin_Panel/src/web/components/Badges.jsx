import { memo } from 'react';

const MAP = {
  // comptes
  active: ['Actif', 'success'], suspended: ['Suspendu', 'warning'], banned: ['Fermé', 'danger'],
  buyer: ['Client', 'secondary'], vendor: ['Vendeur', 'primary'], admin: ['Admin', 'dark'],
  // dossiers
  submitted: ['Déposé', 'info'], under_review: ['En examen', 'primary'], needs_info: ['Incomplet', 'warning'],
  approved: ['Approuvé', 'success'], rejected: ['Refusé', 'danger'], withdrawn: ['Retiré', 'secondary'],
  // remboursements
  requested: ['Demandé', 'info'], rejected_by_vendor: ['Refusé par le vendeur', 'warning'], escalated: ['À trancher', 'danger'],
  refunded: ['Remboursé', 'success'], cancelled: ['Annulé', 'secondary'], failed: ['Échec Stripe', 'danger'],
  // commandes / modération
  paid: ['Payée', 'success'], pending: ['En attente', 'warning'], processing: ['En préparation', 'warning'],
  shipped: ['Expédiée', 'info'], delivered: ['Livrée', 'success'], partial: ['Remb. partiel', 'warning'], full: ['Remboursée', 'secondary'],
};

export const StatusBadge = memo(function StatusBadge({ value }) {
  const [label, tone] = MAP[value] ?? [value, 'secondary'];
  return <span className={`badge rounded-pill text-bg-${tone}`}>{label}</span>;
});

export const Avatar = memo(function Avatar({ name = '', size = 40 }) {
  const initials = name.trim().split(/\s+/).slice(0, 2).map((p) => p[0]?.toUpperCase() ?? '').join('') || '?';
  let hash = 0;
  for (const c of name) hash = (hash * 31 + c.charCodeAt(0)) | 0;
  const hue = Math.abs(hash) % 360;
  return (
    <span className="avatar" style={{ width: size, height: size, fontSize: size * 0.38, background: `linear-gradient(135deg, hsl(${hue} 75% 55%), hsl(${(hue + 40) % 360} 75% 62%))` }}>
      {initials}
    </span>
  );
});

/** Historique d'un dossier / d'un remboursement, étape par étape. */
export const Timeline = memo(function Timeline({ history }) {
  return (
    <ol className="timeline">
      {(history ?? []).map((h, i) => (
        <li key={i} className="timeline__item">
          <div className="d-flex align-items-center gap-2"><StatusBadge value={h.status} /><small className="text-body-secondary">{new Date(h.at).toLocaleString('fr-CA')} · {h.by}</small></div>
          {h.note && <p className="small mb-0 mt-1" style={{ whiteSpace: 'pre-line' }}>{h.note}</p>}
        </li>
      ))}
    </ol>
  );
});
