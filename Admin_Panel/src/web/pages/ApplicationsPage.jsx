import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { Avatar, StatusBadge, Timeline } from '../components/Badges';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { EmptyState, ErrorState, PageLoader } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { useQueryParams } from '../hooks/useQueryParams';
import { formatDateTime, mediaUrl } from '../utils/format';

const FILTERS = [
  ['submitted,under_review', 'À examiner'],
  ['needs_info', 'Incomplets'],
  ['approved', 'Approuvés'],
  ['rejected,withdrawn', 'Refusés / retirés'],
  ['', 'Tous'],
];

/** Dossiers « Devenir vendeur » : examen, demande de compléments, approbation (bienvenue) ou refus motivé. */
export default function ApplicationsPage() {
  useDocumentTitle('Dossiers vendeur');
  const { admin } = useServices();
  const [filter, setFilter] = useState(FILTERS[0][0]);
  const list = useApi((o) => admin.applications(filter, o), [filter]);
  const [params, setParams] = useQueryParams();
  const openId = params.open ?? null;
  const setOpenId = (id) => setParams({ open: id });
  useLiveEvents(() => list.reload(), ['application_submitted']);

  return (
    <>
      <PageHeader title="Dossiers vendeur" subtitle="Chaque étape est notifiée au demandeur, qui suit son dossier dans l'application." />
      <ul className="nav nav-pills mb-3">{FILTERS.map(([v, l]) => (
        <li className="nav-item" key={l}><button type="button" className={`nav-link${filter === v ? ' active' : ''}`} onClick={() => setFilter(v)}>{l}</button></li>
      ))}</ul>
      {list.error && <ErrorState message={list.error} onRetry={list.reload} />}
      {list.loading && !list.data ? <PageLoader /> : (
        <div className="row g-3">
          {list.data?.length === 0 && <EmptyState icon="fa-file-signature" title="Aucun dossier" text="Rien à traiter pour ce filtre." />}
          {list.data?.map((a) => (
            <div className="col-md-6 col-xl-4" key={a._id}>
              <button type="button" className="card h-100 w-100 text-start app-card" onClick={() => setOpenId(a._id)}>
                <div className="card-body">
                  <div className="d-flex gap-3 align-items-center mb-2"><Avatar name={a.storeName} size={44} />
                    <div className="min-w-0 flex-grow-1"><strong className="d-block text-truncate">{a.storeName}</strong><small className="text-body-secondary">{a.userId?.fullName} · {a.address?.city}</small></div>
                    <StatusBadge value={a.status} /></div>
                  <p className="small text-body-secondary mb-2 text-truncate-2">{a.description}</p>
                  <small className="text-body-secondary">Mis à jour {formatDateTime(a.updatedAt)}</small>
                  {a.missingNow?.length > 0 && <div className="small text-warning mt-1"><i className="fa-solid fa-triangle-exclamation me-1" />{a.missingNow.length} élément(s) manquant(s)</div>}
                </div>
              </button>
            </div>
          ))}
        </div>
      )}
      {openId && <ApplicationDialog id={openId} onClose={() => setOpenId(null)} onChanged={list.reload} />}
    </>
  );
}

function ApplicationDialog({ id, onClose, onChanged }) {
  const { admin, notifier } = useServices();
  const app = useApi((o) => admin.application(id, o), [id]);
  const [mode, setMode] = useState(null); // needs_info | rejected | approved
  const [note, setNote] = useState('');
  const [missing, setMissing] = useState([]);
  const [busy, setBusy] = useState(false);
  useEffect(() => { if (app.data) setMissing(app.data.missingNow ?? []); }, [app.data]);

  const review = async (status) => {
    setBusy(true);
    try {
      await admin.reviewApplication(id, { status, note, missing: status === 'needs_info' ? missing : [] });
      notifier.success({ under_review: 'Dossier passé en examen.', needs_info: 'Compléments demandés au demandeur.', approved: 'Boutique approuvée : message de bienvenue envoyé.', rejected: 'Dossier refusé, le demandeur est notifié.' }[status]);
      setMode(null); setNote(''); app.reload(); onChanged();
    } catch (e) { notifier.error(e.message); } finally { setBusy(false); }
  };

  const a = app.data;
  const closed = a && ['approved', 'rejected', 'withdrawn'].includes(a.status);
  return (
    <Modal title={a ? `Dossier — ${a.storeName}` : 'Dossier'} onClose={onClose} size="modal-xl">
      {!a ? <PageLoader /> : (
        <div className="row g-4">
          <div className="col-lg-7">
            <div className="d-flex gap-2 align-items-center mb-3"><StatusBadge value={a.status} /><Link to={`/users/${a.userId?._id}`} onClick={onClose}>{a.userId?.fullName} ({a.userId?.email})</Link></div>
            <dl className="row small mb-3">
              {[['Type', a.businessType === 'company' ? 'Entreprise' : 'Particulier'], ['Nom légal', a.legalName], ['N° d\'entreprise', a.businessNumber || '—'], ['Téléphone', a.phone],
                ['Adresse', [a.address?.line1, a.address?.city, a.address?.state, a.address?.postalCode, a.address?.country].filter(Boolean).join(', ')],
                ['Catégories', a.categories?.join(', ') || '—'], ['Conditions acceptées', a.acceptTerms ? 'Oui' : 'Non']].map(([k, v]) => (
                <div className="col-12 d-flex" key={k}><dt className="col-4 fw-normal text-body-secondary">{k}</dt><dd className="col-8 mb-1">{v}</dd></div>
              ))}
            </dl>
            <p className="small"><strong>Présentation :</strong> {a.description}</p>
            <div className="row g-2 mb-3">
              {[['identity', "Pièce d'identité"], ['proofOfAddress', 'Justificatif de domicile'], ['businessRegistration', 'Immatriculation']].map(([k, label]) => (
                <div className="col-4" key={k}><div className="doc-tile">{a.documents?.[k]
                  ? <a href={mediaUrl(a.documents[k])} target="_blank" rel="noreferrer"><img src={mediaUrl(a.documents[k])} alt={label} /></a>
                  : <span className="text-body-secondary small">Non fourni</span>}<small>{label}</small></div></div>
              ))}
            </div>
            {a.missingNow?.length > 0 && <div className="alert alert-warning small py-2">Manquant selon la vérification automatique : {a.missingNow.join(', ')}</div>}

            {!closed && (
              <div className="d-flex flex-wrap gap-2">
                {a.status === 'submitted' && <button type="button" disabled={busy} className="btn btn-outline-primary" onClick={() => review('under_review')}><i className="fa-solid fa-magnifying-glass me-2" />Commencer l'examen</button>}
                <button type="button" className="btn btn-outline-warning" onClick={() => setMode('needs_info')}><i className="fa-solid fa-pen me-2" />Demander des compléments</button>
                <button type="button" className="btn btn-outline-danger" onClick={() => setMode('rejected')}><i className="fa-solid fa-xmark me-2" />Refuser</button>
                <button type="button" className="btn btn-success" onClick={() => setMode('approved')}><i className="fa-solid fa-check me-2" />Approuver</button>
              </div>
            )}
            {mode && (
              <div className="card mt-3"><div className="card-body">
                {mode === 'needs_info' && (<>
                  <label className="form-label small">Éléments à fournir (un par ligne)</label>
                  <textarea className="form-control mb-2" rows={4} value={missing.join('\n')} onChange={(e) => setMissing(e.target.value.split('\n').map((s) => s.trim()).filter(Boolean))} />
                </>)}
                <label className="form-label small">{mode === 'rejected' ? 'Raison du refus (envoyée au demandeur)' : mode === 'approved' ? 'Mot de bienvenue (facultatif)' : 'Message (facultatif)'}</label>
                <textarea className="form-control mb-2" rows={3} value={note} onChange={(e) => setNote(e.target.value)}
                  placeholder={mode === 'rejected' ? 'Ex. : dossier incomplet, la pièce d\'identité est illisible.' : ''} />
                <div className="d-flex justify-content-end gap-2"><button type="button" className="btn btn-light" onClick={() => setMode(null)}>Annuler</button>
                  <button type="button" disabled={busy} className={`btn btn-${mode === 'rejected' ? 'danger' : mode === 'approved' ? 'success' : 'warning'}`} onClick={() => review(mode)}>Confirmer</button></div>
              </div></div>
            )}
          </div>
          <div className="col-lg-5"><h3 className="h6">Suivi du dossier (visible par le demandeur)</h3><Timeline history={a.history} /></div>
        </div>
      )}
    </Modal>
  );
}
