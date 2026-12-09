import { useState } from 'react';
import { Link } from 'react-router-dom';
import { StatusBadge, Timeline } from '../components/Badges';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { EmptyState, ErrorState, SkeletonRows } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { formatCents, formatDateTime } from '../utils/format';

const REASONS = { not_received: 'Non reçu', damaged: 'Endommagé', wrong_item: 'Mauvais article', not_as_described: 'Non conforme', changed_mind: "Changement d'avis", cancel_before_shipping: 'Annulation avant expédition', other: 'Autre' };
const FILTERS = [['escalated,failed', 'À trancher'], ['requested', 'Chez le vendeur'], ['rejected_by_vendor', 'Refusés par le vendeur'], ['refunded', 'Remboursés'], ['rejected,cancelled', 'Clos'], ['', 'Tous']];

/** Remboursements et litiges. L'admin tranche les contestations, les demandes sans réponse et relance les échecs. */
export default function RefundsPage() {
  useDocumentTitle('Remboursements');
  const { admin } = useServices();
  const [filter, setFilter] = useState(FILTERS[0][0]);
  const list = useApi((o) => admin.refunds(filter, o), [filter]);
  const [open, setOpen] = useState(null);
  useLiveEvents(() => list.reload(), ['refund_requested', 'refund_escalated', 'refund_completed']);

  return (
    <>
      <PageHeader title="Remboursements & litiges" subtitle="Le vendeur répond en premier ; sans réponse sous 3 jours ou en cas de contestation, vous tranchez." />
      <ul className="nav nav-pills mb-3">{FILTERS.map(([v, l]) => (
        <li className="nav-item" key={l}><button type="button" className={`nav-link${filter === v ? ' active' : ''}`} onClick={() => setFilter(v)}>{l}</button></li>
      ))}</ul>
      <div className="card">{list.error ? <ErrorState message={list.error} onRetry={list.reload} /> : (
        <div className="table-responsive"><table className="table table-hover align-middle mb-0">
          <thead><tr><th>Commande</th><th>Client</th><th>Boutique</th><th>Motif</th><th className="text-end">Montant</th><th>Statut</th><th>Mis à jour</th></tr></thead>
          <tbody>
            {list.loading && !list.data ? <SkeletonRows columns={7} /> : list.data?.map((r) => (
              <tr key={r._id} role="button" onClick={() => setOpen(r)}>
                <td>#{r.receiptNumber}</td>
                <td><Link to={`/users/${r.buyerId?._id}`} onClick={(e) => e.stopPropagation()}>{r.buyerId?.fullName}</Link></td>
                <td><Link to={`/users/${r.vendorId?._id}`} onClick={(e) => e.stopPropagation()}>{r.vendorId?.storeName || r.vendorId?.fullName}</Link></td>
                <td>{REASONS[r.reason]}</td>
                <td className="text-end">{formatCents(r.status === 'refunded' ? r.refundedAmount : r.requestedAmount)}</td>
                <td><StatusBadge value={r.status} /></td>
                <td><small>{formatDateTime(r.updatedAt)}</small></td>
              </tr>
            ))}
          </tbody>
        </table>{list.data?.length === 0 && <EmptyState icon="fa-rotate-left" title="Rien ici" text="Aucune demande pour ce filtre." />}</div>
      )}</div>
      {open && <RefundDialog refund={open} onClose={() => setOpen(null)} onDone={() => { setOpen(null); list.reload(); }} />}
    </>
  );
}

function RefundDialog({ refund, onClose, onDone }) {
  const { admin, notifier } = useServices();
  const [amount, setAmount] = useState((refund.requestedAmount / 100).toFixed(2));
  const [note, setNote] = useState('');
  const [restock, setRestock] = useState(false);
  const [busy, setBusy] = useState(false);
  const canDecide = ['requested', 'rejected_by_vendor', 'escalated', 'failed'].includes(refund.status);
  const decide = async (decision) => {
    setBusy(true);
    try { await admin.decideRefund(refund._id, { decision, amount, note, restock }); notifier.success(decision === 'refund' ? 'Client remboursé.' : 'Demande refusée.'); onDone(); }
    catch (e) { notifier.error(e.message); } finally { setBusy(false); }
  };
  return (
    <Modal title={`Remboursement — #${refund.receiptNumber}`} onClose={onClose} size="modal-lg">
      <div className="row g-4">
        <div className="col-md-7">
          <div className="mb-2"><StatusBadge value={refund.status} /> <span className="ms-2">{REASONS[refund.reason]}</span></div>
          {refund.details && <p className="small border rounded p-2">« {refund.details} »</p>}
          <ul className="list-unstyled small">{refund.items.map((i) => <li key={String(i.itemId)}>{i.quantity} × {i.productName} — {formatCents(i.unitPrice * i.quantity)}</li>)}</ul>
          <p className="mb-3"><strong>Demandé : {formatCents(refund.requestedAmount)}</strong>{refund.refundedAmount > 0 && <> · remboursé : {formatCents(refund.refundedAmount)}</>}</p>
          {canDecide && (<>
            <label className="form-label small">Montant à rembourser ($) — partiel possible</label>
            <input type="number" step="0.01" className="form-control mb-2" value={amount} onChange={(e) => setAmount(e.target.value)} />
            <textarea className="form-control mb-2" rows={2} value={note} onChange={(e) => setNote(e.target.value)} placeholder="Décision motivée (envoyée au client et au vendeur)" />
            <div className="form-check mb-3"><input className="form-check-input" type="checkbox" id="rs" checked={restock} onChange={(e) => setRestock(e.target.checked)} /><label className="form-check-label" htmlFor="rs">Article retourné : remettre en stock</label></div>
            <div className="d-flex gap-2 justify-content-end">
              <button type="button" disabled={busy} className="btn btn-outline-danger" onClick={() => decide('reject')}>Refuser</button>
              <button type="button" disabled={busy} className="btn btn-success" onClick={() => decide('refund')}>{refund.status === 'failed' ? 'Relancer le remboursement' : 'Rembourser le client'}</button>
            </div>
            <p className="small text-body-secondary mt-2 mb-0">Si le vendeur a déjà été payé, sa part est reprise automatiquement sur son compte Stripe ; sinon elle est déduite de son prochain versement.</p>
          </>)}
        </div>
        <div className="col-md-5"><h3 className="h6">Historique</h3><Timeline history={refund.history} /></div>
      </div>
    </Modal>
  );
}
