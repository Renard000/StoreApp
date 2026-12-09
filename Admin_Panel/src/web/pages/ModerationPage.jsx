import { useState } from 'react';
import { Link } from 'react-router-dom';
import { StatusBadge } from '../components/Badges';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { EmptyState, ErrorState, SkeletonGrid } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { formatPrice, mediaUrl } from '../utils/format';

/** Les produits publiés par les vendeurs attendent votre approbation avant d'être visibles. */
export default function ModerationPage() {
  useDocumentTitle('Modération');
  const { admin, notifier } = useServices();
  const [status, setStatus] = useState('pending');
  const list = useApi((o) => admin.moderationQueue(status, o), [status]);
  const [rejecting, setRejecting] = useState(null);
  const [reason, setReason] = useState('');
  useLiveEvents(() => list.reload(), ['product_submitted']);

  const moderate = async (product, decision, why = '') => {
    try {
      await admin.moderate(product._id, { status: decision, reason: why });
      notifier.success(decision === 'approved' ? 'Produit publié.' : 'Produit refusé, le vendeur est notifié.');
      list.setData((d) => d.filter((p) => p._id !== product._id));
      setRejecting(null); setReason('');
    } catch (e) { notifier.error(e.message); }
  };

  return (
    <>
      <PageHeader title="Modération des produits" subtitle="Vérifiez photos, prix et description avant publication." />
      <ul className="nav nav-pills mb-3">{[['pending', 'En attente'], ['rejected', 'Refusés'], ['approved', 'Approuvés']].map(([v, l]) => (
        <li className="nav-item" key={v}><button type="button" className={`nav-link${status === v ? ' active' : ''}`} onClick={() => setStatus(v)}>{l}</button></li>
      ))}</ul>
      {list.error && <ErrorState message={list.error} onRetry={list.reload} />}
      {list.loading && !list.data ? <SkeletonGrid /> : (
        <div className="row g-3">
          {list.data?.length === 0 && <EmptyState icon="fa-box-open" title="Rien à modérer" text="Tous les produits sont traités." />}
          {list.data?.map((p) => (
            <div className="col-md-6 col-xl-4" key={p._id}><div className="card h-100">
              <div className="d-flex gap-1 p-2 overflow-auto" style={{ background: '#f4f5f9' }}>
                {p.images.map((img) => <img key={img} src={mediaUrl(img)} alt="" height={110} style={{ objectFit: 'contain', borderRadius: 8, background: '#fff' }} />)}
              </div>
              <div className="card-body d-flex flex-column">
                <div className="d-flex justify-content-between gap-2"><strong>{p.productName}</strong><StatusBadge value={p.moderation?.status} /></div>
                <div className="text-primary fw-bold">{formatPrice(p.productPrice)} <span className="text-body-secondary fw-normal small">· stock {p.quantity} · {p.category} › {p.subCategory}</span></div>
                <p className="small text-body-secondary mt-2 mb-2 text-truncate-3">{p.description}</p>
                <small className="mb-3">Par <Link to={`/users/${p.vendorId?._id}`}>{p.vendorId?.storeName || p.vendorId?.fullName}</Link></small>
                {p.moderation?.reason && <div className="alert alert-danger small py-1">{p.moderation.reason}</div>}
                <div className="mt-auto d-flex gap-2">
                  {status !== 'rejected' && <button type="button" className="btn btn-outline-danger flex-fill" onClick={() => setRejecting(p)}>Refuser</button>}
                  {status !== 'approved' && <button type="button" className="btn btn-success flex-fill" onClick={() => moderate(p, 'approved')}>Approuver</button>}
                </div>
              </div>
            </div></div>
          ))}
        </div>
      )}
      {rejecting && (
        <Modal title={`Refuser « ${rejecting.productName} »`} onClose={() => setRejecting(null)}>
          <textarea className="form-control mb-3" rows={3} value={reason} onChange={(e) => setReason(e.target.value)} placeholder="Ex. : photos floues, prix incohérent, description trop courte…" />
          <div className="d-flex justify-content-end gap-2"><button type="button" className="btn btn-light" onClick={() => setRejecting(null)}>Annuler</button>
            <button type="button" className="btn btn-danger" disabled={reason.trim().length < 5} onClick={() => moderate(rejecting, 'rejected', reason)}>Refuser</button></div>
        </Modal>
      )}
    </>
  );
}
