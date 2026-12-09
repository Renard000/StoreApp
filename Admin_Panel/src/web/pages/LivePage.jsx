import { useCallback, useState } from 'react';
import { Link } from 'react-router-dom';
import { PageHeader } from '../components/PageHeader';
import { ErrorState } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents, useLiveStatus } from '../hooks/useLive';
import { formatCents, formatNumber, timeAgo } from '../utils/format';

const EVENT_VIEW = {
  order_paid: { icon: 'fa-bag-shopping', tone: 'success', text: (d) => `${d.buyerName || 'Un client'} a payé ${formatCents(d.total)} — #${d.receiptNumber}${d.city ? ` · ${d.city}` : ''}`, to: (d) => `/users/${d.buyerId}` },
  user_registered: { icon: 'fa-user-plus', tone: 'primary', text: (d) => `Nouvelle inscription : ${d.fullName}`, to: (d) => `/users/${d.userId}` },
  application_submitted: { icon: 'fa-file-signature', tone: 'info', text: (d) => `Dossier vendeur déposé : ${d.storeName}`, to: () => '/applications' },
  application_approved: { icon: 'fa-circle-check', tone: 'success', text: (d) => `Boutique approuvée : ${d.storeName}`, to: () => '/applications' },
  application_rejected: { icon: 'fa-circle-xmark', tone: 'danger', text: (d) => `Dossier refusé : ${d.storeName}`, to: () => '/applications' },
  application_needs_info: { icon: 'fa-pen', tone: 'warning', text: (d) => `Compléments demandés : ${d.storeName}`, to: () => '/applications' },
  application_under_review: { icon: 'fa-magnifying-glass', tone: 'primary', text: (d) => `Dossier en examen : ${d.storeName}`, to: () => '/applications' },
  refund_requested: { icon: 'fa-rotate-left', tone: 'warning', text: (d) => `Remboursement demandé : #${d.receiptNumber} (${formatCents(d.amount)})`, to: () => '/refunds' },
  refund_escalated: { icon: 'fa-scale-balanced', tone: 'danger', text: (d) => `Litige à trancher : #${d.receiptNumber}`, to: () => '/refunds' },
  refund_completed: { icon: 'fa-money-bill-transfer', tone: 'success', text: (d) => `Remboursé : ${formatCents(d.amount)} — #${d.receiptNumber}`, to: () => '/refunds' },
  deletion_requested: { icon: 'fa-user-xmark', tone: 'danger', text: (d) => `Suppression de compte demandée : ${d.fullName}`, to: () => '/deletions' },
  product_submitted: { icon: 'fa-box', tone: 'info', text: (d) => `Produit à approuver : ${d.name}`, to: () => '/moderation' },
};

/** Centre de contrôle : chiffres du jour + fil d'activité en temps réel. */
export default function LivePage() {
  useDocumentTitle('En direct');
  const { admin } = useServices();
  const overview = useApi((o) => admin.overview(o));
  const status = useLiveStatus();
  const [feed, setFeed] = useState([]);

  const onEvent = useCallback((event) => {
    if (!EVENT_VIEW[event.type]) return;
    setFeed((list) => (list.some((e) => e.id === event.id) ? list : [event, ...list].slice(0, 60)));
    if (['order_paid', 'user_registered', 'application_submitted', 'refund_escalated', 'product_submitted'].includes(event.type)) overview.reload();
  }, [overview.reload]); // eslint-disable-line react-hooks/exhaustive-deps
  useLiveEvents(onEvent);

  const o = overview.data;
  const kpis = o ? [
    { label: "Ventes aujourd'hui", value: formatCents(o.today.revenue), sub: `${o.today.orders} commande(s)`, icon: 'fa-sack-dollar', tone: 'success' },
    { label: 'Clients', value: formatNumber(o.users.buyer), sub: `+${o.users.newToday} aujourd'hui`, icon: 'fa-users', tone: 'primary' },
    { label: 'Vendeurs', value: formatNumber(o.users.vendor), sub: `${o.users.online} en ligne (5 min)`, icon: 'fa-store', tone: 'info' },
    { label: "Chiffre d'affaires total", value: formatCents(o.allTime.revenue), sub: `${formatCents(o.allTime.refunded)} remboursés`, icon: 'fa-chart-line', tone: 'warning' },
  ] : [];

  return (
    <>
      <PageHeader
        title="En direct"
        subtitle="Ce qui se passe sur la marketplace, à la seconde près."
        actions={<span className={`live-pill is-${status}`}><span className="live-pill__dot" />{status === 'online' ? 'Connecté en temps réel' : status === 'connecting' ? 'Connexion…' : 'Reconnexion…'}</span>}
      />
      {overview.error && <ErrorState message={overview.error} onRetry={overview.reload} />}
      <div className="row g-3 mb-3">
        {(o ? kpis : Array.from({ length: 4 })).map((k, i) => (
          <div className="col-sm-6 col-xl-3" key={i}>
            <div className="card h-100"><div className="card-body d-flex gap-3 align-items-center">
              {k ? <>
                <span className={`stat-card__icon tone-${k.tone}`}><i className={`fa-solid ${k.icon}`} /></span>
                <div><div className="stat-card__label">{k.label}</div><div className="stat-card__value">{k.value}</div><small className="text-body-secondary">{k.sub}</small></div>
              </> : <span className="skeleton skeleton--value w-100" />}
            </div></div>
          </div>
        ))}
      </div>

      <div className="row g-3">
        <div className="col-lg-8">
          <div className="card h-100">
            <div className="card-header d-flex justify-content-between align-items-center"><strong>Fil d'activité</strong><small className="text-body-secondary">Achats, inscriptions, dossiers, litiges…</small></div>
            <ul className="list-group list-group-flush live-feed">
              {feed.length === 0 && <li className="list-group-item text-body-secondary small py-4 text-center">En attente d'activité… Les événements apparaîtront ici instantanément.</li>}
              {feed.map((e) => {
                const v = EVENT_VIEW[e.type];
                return (
                  <li key={e.id} className="list-group-item live-feed__item">
                    <Link to={v.to(e.data)} className="d-flex gap-3 align-items-center text-reset text-decoration-none">
                      <span className={`stat-card__icon tone-${v.tone} live-feed__icon`}><i className={`fa-solid ${v.icon}`} /></span>
                      <span className="flex-grow-1">{v.text(e.data)}</span>
                      <small className="text-body-secondary text-nowrap">{timeAgo(e.at)}</small>
                    </Link>
                  </li>
                );
              })}
            </ul>
          </div>
        </div>
        <div className="col-lg-4">
          <div className="card h-100"><div className="card-header"><strong>À traiter</strong></div>
            <div className="list-group list-group-flush">
              <Link to="/applications" className="list-group-item list-group-item-action d-flex justify-content-between">Dossiers vendeur à examiner <span className="badge text-bg-primary">{o?.todo.applications ?? '…'}</span></Link>
              <Link to="/refunds" className="list-group-item list-group-item-action d-flex justify-content-between">Litiges / échecs de remboursement <span className="badge text-bg-danger">{o?.todo.refunds ?? '…'}</span></Link>
              <Link to="/moderation" className="list-group-item list-group-item-action d-flex justify-content-between">Produits à approuver <span className="badge text-bg-warning">{o?.todo.products ?? '…'}</span></Link>
              <Link to="/map" className="list-group-item list-group-item-action">Voir la carte des utilisateurs <i className="fa-solid fa-arrow-right float-end" /></Link>
              <Link to="/trends" className="list-group-item list-group-item-action">Tendances et recherches <i className="fa-solid fa-arrow-right float-end" /></Link>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}
