import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Avatar, StatusBadge, Timeline } from '../components/Badges';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { EmptyState, ErrorState, PageLoader } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { formatDateTime } from '../utils/format';

const FILTERS = [['pending', 'À traiter'], ['completed', 'Supprimés'], ['rejected,cancelled', 'Refusés / annulés'], ['', 'Toutes']];

/**
 * Demandes de suppression de compte (Loi 25 / LPRPDE / RGPD).
 * Délai légal visé : 30 jours. L'exécution efface les données personnelles et garde les factures anonymisées.
 */
export default function DeletionsPage() {
  useDocumentTitle('Suppressions de compte');
  const { admin, notifier } = useServices();
  const [filter, setFilter] = useState('pending');
  const list = useApi((o) => admin.deletions(filter, o), [filter]);
  const [open, setOpen] = useState(null);
  const [note, setNote] = useState('');
  const [busy, setBusy] = useState(false);
  useLiveEvents(() => list.reload(), ['deletion_requested', 'deletion_cancelled']);

  const decide = async (action) => {
    setBusy(true);
    try {
      await admin.decideDeletion(open._id, { action, note });
      notifier.success(action === 'complete' ? 'Compte supprimé : données personnelles effacées.' : 'Demande refusée, l\'utilisateur est notifié.');
      setOpen(null); setNote(''); list.reload();
    } catch (e) { notifier.error(e.message); } finally { setBusy(false); }
  };
  const daysLeft = (d) => 30 - Math.floor((Date.now() - new Date(d.createdAt).getTime()) / 86400000);

  return (
    <>
      <PageHeader title="Suppressions de compte" subtitle="Droit à l'effacement : traitez chaque demande dans les 30 jours." />
      <ul className="nav nav-pills mb-3">{FILTERS.map(([v, l]) => (
        <li className="nav-item" key={l}><button type="button" className={`nav-link${filter === v ? ' active' : ''}`} onClick={() => setFilter(v)}>{l}</button></li>
      ))}</ul>
      {list.error && <ErrorState message={list.error} onRetry={list.reload} />}
      {list.loading && !list.data ? <PageLoader /> : (
        <div className="row g-3">
          {list.data?.length === 0 && <EmptyState icon="fa-user-xmark" title="Aucune demande" text="Rien à traiter." />}
          {list.data?.map((d) => (
            <div className="col-md-6 col-xl-4" key={d._id}>
              <button type="button" className="card h-100 w-100 text-start app-card" onClick={() => setOpen(d)}>
                <div className="card-body">
                  <div className="d-flex gap-3 align-items-center mb-2">
                    <Avatar name={d.fullName} size={44} />
                    <div className="min-w-0 flex-grow-1"><strong className="d-block text-truncate">{d.fullName}</strong><small className="text-body-secondary text-truncate d-block">{d.email}</small></div>
                    <StatusBadge value={d.status === 'completed' ? 'refunded' : d.status === 'pending' ? 'requested' : d.status} />
                  </div>
                  {d.reason && <p className="small text-body-secondary mb-2 text-truncate-2">« {d.reason} »</p>}
                  <small className="text-body-secondary">Demandé {formatDateTime(d.createdAt)}</small>
                  {d.status === 'pending' && <div className={`small mt-1 fw-semibold ${daysLeft(d) <= 5 ? 'text-danger' : 'text-warning'}`}><i className="fa-solid fa-hourglass-half me-1" />{Math.max(0, daysLeft(d))} jour(s) restant(s)</div>}
                  {d.blockers?.length > 0 && <div className="small text-danger mt-1"><i className="fa-solid fa-triangle-exclamation me-1" />{d.blockers.join(' · ')}</div>}
                </div>
              </button>
            </div>
          ))}
        </div>
      )}
      {open && (
        <Modal title={`Suppression — ${open.fullName}`} onClose={() => setOpen(null)} size="modal-lg">
          <div className="row g-4">
            <div className="col-md-7">
              <p className="mb-1"><Link to={`/users/${open.userId}`}>Ouvrir la fiche</Link> · {open.email}</p>
              {open.reason && <p className="small border rounded p-2">« {open.reason} »</p>}
              {open.blockers?.length > 0 && <div className="alert alert-warning small">À régler avant de supprimer : {open.blockers.join(', ')}.</div>}
              {open.status === 'pending' && (<>
                <div className="alert alert-light small">
                  <strong>Ce qui sera effacé :</strong> nom, e-mail, mot de passe, téléphone, adresse, position, appareils, historique de navigation, messages, notifications, pièces du dossier vendeur. Les produits du vendeur sont retirés.<br />
                  <strong>Conservé sans nom :</strong> les commandes et paiements (obligation comptable).
                </div>
                <textarea className="form-control mb-2" rows={2} value={note} onChange={(e) => setNote(e.target.value)} placeholder="Note (obligatoire pour refuser : ex. commande en cours à livrer)" />
                <div className="d-flex gap-2 justify-content-end">
                  <button type="button" disabled={busy} className="btn btn-outline-secondary" onClick={() => decide('reject')}>Reporter / refuser</button>
                  <button type="button" disabled={busy} className="btn btn-danger" onClick={() => decide('complete')}><i className="fa-solid fa-user-xmark me-2" />Supprimer définitivement</button>
                </div>
              </>)}
            </div>
            <div className="col-md-5"><h3 className="h6">Historique</h3><Timeline history={open.history} /></div>
          </div>
        </Modal>
      )}
    </>
  );
}
