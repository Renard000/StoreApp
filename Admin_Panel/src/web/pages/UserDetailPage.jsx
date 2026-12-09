import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Avatar, StatusBadge, Timeline } from '../components/Badges';
import { BarList } from '../components/Charts';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { ErrorState, PageLoader } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatCents, formatDateTime, formatPrice, mediaUrl, timeAgo } from '../utils/format';

const TABS = [
  ['overview', 'Aperçu', 'fa-id-card'],
  ['insights', 'Tendances & recommandations', 'fa-wand-magic-sparkles'],
  ['orders', 'Achats', 'fa-bag-shopping'],
  ['vendor', 'Boutique', 'fa-store'],
  ['application', 'Dossier vendeur', 'fa-file-signature'],
  ['refunds', 'Remboursements', 'fa-rotate-left'],
  ['notifications', 'Notifications', 'fa-bell'],
];

const ACTIVITY_LABEL = { search: 'Recherche', browse: 'Catégorie', view: 'Consultation', favorite: 'Favori', add_to_cart: 'Panier', purchase: 'Achat' };

export default function UserDetailPage() {
  const { id } = useParams();
  const { admin, notifier } = useServices();
  const detail = useApi((o) => admin.user(id, o), [id]);
  const [tab, setTab] = useState('overview');
  const [dialog, setDialog] = useState(null); // 'status' | 'notify' | { refundOrder }
  useDocumentTitle(detail.data?.user.fullName ?? 'Utilisateur');

  if (detail.error) return <ErrorState message={detail.error} onRetry={detail.reload} />;
  if (!detail.data) return <PageLoader />;
  const { user, buyer, vendor, applications, refundsAsBuyer, refundsAsVendor, notifications } = detail.data;

  const update = async (body, message) => {
    try {
      const saved = await admin.updateUser(id, body);
      detail.setData((d) => ({ ...d, user: { ...d.user, ...saved } }));
      notifier.success(message);
      return true;
    } catch (e) { notifier.error(e.message); return false; }
  };

  return (
    <>
      <PageHeader
        title={<span className="d-flex align-items-center gap-3"><Avatar name={user.fullName} size={52} /><span>{user.fullName} {user.verified && <i className="fa-solid fa-circle-check text-primary fs-5" title="Vérifié" />}</span></span>}
        subtitle={<>{user.email} · inscrit le {formatDateTime(user.createdAt)} · vu {timeAgo(user.lastSeenAt)}</>}
        actions={<>
          <Link to="/users" className="btn btn-light"><i className="fa-solid fa-arrow-left me-2" />Utilisateurs</Link>
          <button type="button" className="btn btn-outline-primary" onClick={() => setDialog('notify')}><i className="fa-solid fa-paper-plane me-2" />Message</button>
          <button type="button" className="btn btn-primary" onClick={() => setDialog('status')}><i className="fa-solid fa-user-gear me-2" />Gérer le compte</button>
        </>}
      />

      <div className="d-flex flex-wrap gap-2 mb-3">
        <StatusBadge value={user.role} /><StatusBadge value={user.status ?? 'active'} />
        {user.statusReason && user.status !== 'active' && <span className="badge text-bg-light">Raison : {user.statusReason}</span>}
        {user.storeName && <span className="badge text-bg-light"><i className="fa-solid fa-store me-1" />{user.storeName}</span>}
        {user.city && <span className="badge text-bg-light"><i className="fa-solid fa-location-dot me-1" />{[user.locality, user.city, user.state].filter(Boolean).join(', ')}</span>}
        {user.stripeAccountId && <span className={`badge ${user.payoutsEnabled ? 'text-bg-success' : 'text-bg-warning'}`}>Stripe {user.payoutsEnabled ? 'prêt' : 'incomplet'}</span>}
      </div>

      <ul className="nav nav-pills mb-3 flex-nowrap overflow-auto">
        {TABS.filter(([k]) => k !== 'vendor' || user.role !== 'buyer').map(([key, label, icon]) => (
          <li className="nav-item" key={key}><button type="button" className={`nav-link text-nowrap${tab === key ? ' active' : ''}`} onClick={() => setTab(key)}><i className={`fa-solid ${icon} me-2`} />{label}</button></li>
        ))}
      </ul>

      {tab === 'overview' && (
        <div className="row g-3">
          {[['Commandes', buyer.orders], ['Dépensé', formatCents(buyer.spent)], ['Remboursé', formatCents(buyer.refunded)],
            ...(user.role !== 'buyer' ? [['Ventes (articles)', vendor.units], ["Chiffre d'affaires", formatCents(vendor.gross)], ['Versé au vendeur', formatCents(vendor.paidOut)]] : [])]
            .map(([label, value]) => (
              <div className="col-6 col-lg-2" key={label}><div className="card h-100"><div className="card-body"><div className="stat-card__label">{label}</div><div className="stat-card__value">{value}</div></div></div></div>
            ))}
          <div className="col-lg-6"><div className="card h-100"><div className="card-header"><strong>Note interne</strong></div><div className="card-body">
            <AdminNote initial={user.adminNote} onSave={(adminNote) => update({ adminNote }, 'Note enregistrée.')} />
          </div></div></div>
          <div className="col-lg-6"><div className="card h-100"><div className="card-header"><strong>Profil</strong></div><div className="card-body small">
            <ProfileEditor user={user} onSave={(body) => update(body, 'Profil mis à jour.')} />
          </div></div></div>
        </div>
      )}

      {tab === 'insights' && <InsightsTab userId={id} />}

      {tab === 'orders' && (
        <div className="card"><div className="table-responsive"><table className="table align-middle mb-0">
          <thead><tr><th>Commande</th><th>Date</th><th>Articles</th><th>Statut</th><th className="text-end">Total</th><th /></tr></thead>
          <tbody>{buyer.recentOrders.map((o) => (
            <tr key={o._id}>
              <td>#{o.receiptNumber}</td><td>{formatDateTime(o.createdAt)}</td>
              <td className="small">{o.items.map((i) => `${i.quantity}× ${i.productName}`).join(', ')}</td>
              <td><StatusBadge value={o.status} /> {o.refundStatus && o.refundStatus !== 'none' && <StatusBadge value={o.refundStatus} />}</td>
              <td className="text-end">{formatCents(o.total)}</td>
              <td className="text-end">{o.status === 'paid' && o.refundStatus !== 'full' && <button type="button" className="btn btn-sm btn-outline-danger" onClick={() => setDialog({ refundOrder: o })}>Rembourser</button>}</td>
            </tr>
          ))}</tbody>
        </table>{buyer.recentOrders.length === 0 && <p className="p-3 mb-0 text-body-secondary">Aucune commande.</p>}</div></div>
      )}

      {tab === 'vendor' && (
        <div className="row g-3">{vendor.products.map((p) => (
          <div className="col-sm-6 col-xl-3" key={p._id}><div className="card h-100">
            <img src={mediaUrl(p.images[0])} alt="" className="card-img-top" style={{ height: 140, objectFit: 'contain', background: '#f4f5f9' }} />
            <div className="card-body"><strong className="d-block text-truncate">{p.productName}</strong><span>{formatPrice(p.productPrice)} · stock {p.quantity}</span><div className="mt-1"><StatusBadge value={p.moderation?.status ?? 'approved'} /></div></div>
          </div></div>
        ))}{vendor.products.length === 0 && <p className="text-body-secondary">Aucun produit.</p>}</div>
      )}

      {tab === 'application' && (applications.length === 0 ? <p className="text-body-secondary">Aucun dossier vendeur.</p> : applications.map((a) => (
        <div className="card mb-3" key={a._id}><div className="card-body">
          <div className="d-flex justify-content-between"><strong>{a.storeName}</strong><StatusBadge value={a.status} /></div>
          <Link to={`/applications?open=${a._id}`} className="small">Ouvrir le dossier</Link>
          <Timeline history={a.history} />
        </div></div>
      )))}

      {tab === 'refunds' && (
        <div className="row g-3">
          {[['En tant que client', refundsAsBuyer], ['En tant que vendeur', refundsAsVendor]].map(([title, list]) => (
            <div className="col-lg-6" key={title}><div className="card h-100"><div className="card-header"><strong>{title}</strong></div>
              <ul className="list-group list-group-flush">
                {list.length === 0 && <li className="list-group-item text-body-secondary small">Aucun.</li>}
                {list.map((r) => <li className="list-group-item d-flex justify-content-between" key={r._id}><span>#{r.receiptNumber} · {formatCents(r.requestedAmount)}</span><StatusBadge value={r.status} /></li>)}
              </ul>
            </div></div>
          ))}
        </div>
      )}

      {tab === 'notifications' && (
        <div className="card"><ul className="list-group list-group-flush">
          {notifications.length === 0 && <li className="list-group-item text-body-secondary">Aucune notification.</li>}
          {notifications.map((n) => (
            <li className="list-group-item" key={n._id}>
              <div className="d-flex justify-content-between"><strong>{n.title}</strong><small className="text-body-secondary">{formatDateTime(n.createdAt)} {n.read ? '· lue' : '· non lue'}</small></div>
              <div className="small" style={{ whiteSpace: 'pre-line' }}>{n.body}</div>
            </li>
          ))}
        </ul></div>
      )}

      {dialog === 'status' && <AccountDialog user={user} onClose={() => setDialog(null)} onSave={async (body) => { if (await update(body, 'Compte mis à jour.')) setDialog(null); }} />}
      {dialog === 'notify' && <NotifyDialog onClose={() => setDialog(null)} onSend={async (body) => {
        try { await admin.notifyUser(id, body); notifier.success('Message envoyé.'); setDialog(null); detail.reload(); } catch (e) { notifier.error(e.message); }
      }} />}
      {dialog?.refundOrder && <RefundOrderDialog order={dialog.refundOrder} onClose={() => setDialog(null)} onDone={() => { setDialog(null); detail.reload(); }} />}
    </>
  );
}

function AdminNote({ initial, onSave }) {
  const [value, setValue] = useState(initial ?? '');
  return (<>
    <textarea className="form-control mb-2" rows={4} value={value} onChange={(e) => setValue(e.target.value)} placeholder="Visible seulement par les administrateurs…" />
    <button type="button" className="btn btn-sm btn-primary" onClick={() => onSave(value)}>Enregistrer</button>
  </>);
}

function ProfileEditor({ user, onSave }) {
  const [form, setForm] = useState({ fullName: user.fullName, phone: user.phone ?? '', locality: user.locality ?? '', city: user.city ?? '', state: user.state ?? '', storeName: user.storeName ?? '' });
  const set = (k) => (e) => setForm((f) => ({ ...f, [k]: e.target.value }));
  return (<div className="row g-2">
    {[['fullName', 'Nom complet'], ['phone', 'Téléphone'], ['locality', 'Adresse / quartier'], ['city', 'Ville'], ['state', 'Province'], ...(user.role !== 'buyer' ? [['storeName', 'Nom de la boutique']] : [])].map(([k, label]) => (
      <div className="col-sm-6" key={k}><label className="form-label small mb-1">{label}</label><input className="form-control form-control-sm" value={form[k]} onChange={set(k)} /></div>
    ))}
    <div className="col-12"><button type="button" className="btn btn-sm btn-primary" onClick={() => onSave(form)}>Mettre à jour</button></div>
  </div>);
}

function AccountDialog({ user, onClose, onSave }) {
  const [role, setRole] = useState(user.role);
  const [status, setStatus] = useState(user.status ?? 'active');
  const [statusReason, setReason] = useState(user.statusReason ?? '');
  const [verified, setVerified] = useState(Boolean(user.verified));
  return (
    <Modal title="Gérer le compte" onClose={onClose}>
      <label className="form-label">Rôle</label>
      <select className="form-select mb-3" value={role} onChange={(e) => setRole(e.target.value)}>
        <option value="buyer">Client</option><option value="vendor">Vendeur</option><option value="admin">Administrateur</option>
      </select>
      <label className="form-label">Statut</label>
      <div className="btn-group w-100 mb-2">
        {[['active', 'Actif', 'success'], ['suspended', 'Suspendu', 'warning'], ['banned', 'Fermé', 'danger']].map(([v, l, t]) => (
          <button key={v} type="button" className={`btn btn-${status === v ? '' : 'outline-'}${t}`} onClick={() => setStatus(v)}>{l}</button>
        ))}
      </div>
      {status !== 'active' && <textarea className="form-control mb-3" rows={2} value={statusReason} onChange={(e) => setReason(e.target.value)} placeholder="Raison (communiquée à l'utilisateur à la connexion)" />}
      <div className="form-check form-switch mb-3"><input className="form-check-input" type="checkbox" id="verified" checked={verified} onChange={(e) => setVerified(e.target.checked)} /><label className="form-check-label" htmlFor="verified">Compte vérifié (badge)</label></div>
      <div className="d-flex justify-content-end gap-2"><button type="button" className="btn btn-light" onClick={onClose}>Annuler</button>
        <button type="button" className="btn btn-primary" onClick={() => onSave({ role, status, statusReason, verified })}>Enregistrer</button></div>
    </Modal>
  );
}

function NotifyDialog({ onClose, onSend }) {
  const [title, setTitle] = useState('');
  const [body, setBody] = useState('');
  return (
    <Modal title="Envoyer un message" onClose={onClose}>
      <input className="form-control mb-2" placeholder="Titre" value={title} onChange={(e) => setTitle(e.target.value)} />
      <textarea className="form-control mb-3" rows={4} placeholder="Message" value={body} onChange={(e) => setBody(e.target.value)} />
      <div className="d-flex justify-content-end gap-2"><button type="button" className="btn btn-light" onClick={onClose}>Annuler</button>
        <button type="button" className="btn btn-primary" disabled={!title.trim()} onClick={() => onSend({ title, body })}>Envoyer la notification</button></div>
    </Modal>
  );
}

export function RefundOrderDialog({ order, onClose, onDone }) {
  const { admin, notifier } = useServices();
  const [qty, setQty] = useState(() => Object.fromEntries(order.items.map((i) => [i._id, i.quantity - (i.refundedQuantity ?? 0)])));
  const [amount, setAmount] = useState('');
  const [note, setNote] = useState('');
  const [restock, setRestock] = useState(false);
  const [busy, setBusy] = useState(false);
  const items = order.items.filter((i) => qty[i._id] > 0).map((i) => ({ itemId: i._id, quantity: qty[i._id] }));
  const total = order.items.reduce((s, i) => s + i.unitPrice * (qty[i._id] || 0), 0);
  const submit = async () => {
    setBusy(true);
    try { await admin.refundOrder(order._id, { items, amount: amount || undefined, note, restock }); notifier.success('Remboursement effectué.'); onDone(); }
    catch (e) { notifier.error(e.message); } finally { setBusy(false); }
  };
  return (
    <Modal title={`Rembourser #${order.receiptNumber}`} onClose={onClose}>
      {order.items.map((i) => (
        <div className="d-flex align-items-center gap-2 mb-2" key={i._id}>
          <span className="flex-grow-1 small">{i.productName} <span className="text-body-secondary">({formatCents(i.unitPrice)})</span></span>
          <input type="number" className="form-control form-control-sm" style={{ width: 80 }} min={0} max={i.quantity - (i.refundedQuantity ?? 0)}
            value={qty[i._id]} onChange={(e) => setQty((q) => ({ ...q, [i._id]: Math.max(0, Math.min(i.quantity - (i.refundedQuantity ?? 0), Number(e.target.value))) }))} />
        </div>
      ))}
      <label className="form-label small mt-2">Montant personnalisé (facultatif, en $) — sinon {formatCents(total)}</label>
      <input className="form-control mb-2" type="number" step="0.01" value={amount} onChange={(e) => setAmount(e.target.value)} />
      <textarea className="form-control mb-2" rows={2} placeholder="Note pour le client et le vendeur" value={note} onChange={(e) => setNote(e.target.value)} />
      <div className="form-check mb-3"><input className="form-check-input" type="checkbox" id="restock" checked={restock} onChange={(e) => setRestock(e.target.checked)} /><label className="form-check-label" htmlFor="restock">Remettre les articles en stock</label></div>
      <div className="d-flex justify-content-end gap-2"><button type="button" className="btn btn-light" onClick={onClose}>Annuler</button>
        <button type="button" className="btn btn-danger" disabled={busy || items.length === 0} onClick={submit}>{busy ? 'Remboursement…' : 'Rembourser'}</button></div>
    </Modal>
  );
}

/** Profil d'intérêt + recommandations de l'algorithme ; l'admin coche et envoie une sélection au client. */
function InsightsTab({ userId }) {
  const { admin, notifier } = useServices();
  const insights = useApi((o) => admin.insights(userId, o), [userId]);
  const [picked, setPicked] = useState([]);
  const [message, setMessage] = useState('');
  if (insights.error) return <ErrorState message={insights.error} onRetry={insights.reload} />;
  if (!insights.data) return <PageLoader />;
  const d = insights.data;
  const toggle = (id) => setPicked((p) => (p.includes(id) ? p.filter((x) => x !== id) : [...p, id]));
  const send = async () => {
    try { await admin.recommend(userId, { productIds: picked, message }); notifier.success('Sélection envoyée au client.'); setPicked([]); setMessage(''); }
    catch (e) { notifier.error(e.message); }
  };
  return (
    <div className="row g-3">
      <div className="col-12"><div className="card"><div className="card-body d-flex flex-wrap gap-4">
        {Object.entries(d.counts).map(([k, v]) => <div key={k}><div className="stat-card__label">{ACTIVITY_LABEL[k] ?? k}</div><div className="stat-card__value">{v}</div></div>)}
        <small className="text-body-secondary align-self-end">90 derniers jours</small>
      </div></div></div>
      <div className="col-lg-4"><div className="card h-100"><div className="card-header"><strong>Catégories préférées</strong></div><div className="card-body"><BarList rows={d.topCategories} labelKey="name" valueKey="score" format={(v) => v.toFixed(1)} /></div></div></div>
      <div className="col-lg-4"><div className="card h-100"><div className="card-header"><strong>Sous-catégories</strong></div><div className="card-body"><BarList rows={d.topSubCategories} labelKey="name" valueKey="score" tone="info" format={(v) => v.toFixed(1)} /></div></div></div>
      <div className="col-lg-4"><div className="card h-100"><div className="card-header"><strong>Recherches</strong></div><div className="card-body"><BarList rows={d.topSearches} labelKey="name" valueKey="score" tone="warning" format={(v) => v.toFixed(1)} empty="Aucune recherche" /></div></div></div>

      <div className="col-lg-8"><div className="card h-100">
        <div className="card-header d-flex justify-content-between"><strong>Recommandations de l'algorithme</strong><small className="text-body-secondary">Cochez puis envoyez au client</small></div>
        <ul className="list-group list-group-flush">
          {d.recommendations.map((r) => (
            <li className="list-group-item d-flex gap-3 align-items-center" key={r.productId}>
              <input type="checkbox" className="form-check-input" checked={picked.includes(r.productId)} onChange={() => toggle(r.productId)} aria-label={r.name} />
              <img src={mediaUrl(r.image)} alt="" width={48} height={48} style={{ objectFit: 'contain', background: '#f4f5f9', borderRadius: 8 }} />
              <div className="flex-grow-1 min-w-0"><strong className="d-block text-truncate">{r.name}</strong><small className="text-body-secondary">{r.reason} · {r.subCategory}</small></div>
              <div className="text-end"><div>{formatPrice(r.price)}</div><span className="badge text-bg-light" title="Score de pertinence">{Math.round(r.score * 100)} %</span></div>
            </li>
          ))}
        </ul>
        <div className="card-footer d-flex gap-2">
          <input className="form-control" placeholder="Message personnalisé (facultatif)" value={message} onChange={(e) => setMessage(e.target.value)} />
          <button type="button" className="btn btn-primary text-nowrap" disabled={!picked.length} onClick={send}><i className="fa-solid fa-paper-plane me-2" />Envoyer ({picked.length})</button>
        </div>
      </div></div>
      <div className="col-lg-4"><div className="card h-100"><div className="card-header"><strong>Activité récente</strong></div>
        <ul className="list-group list-group-flush small" style={{ maxHeight: 460, overflow: 'auto' }}>
          {d.recent.length === 0 && <li className="list-group-item text-body-secondary">Aucune activité.</li>}
          {d.recent.map((e, i) => (
            <li className="list-group-item" key={i}><strong>{ACTIVITY_LABEL[e.type]}</strong> {e.query ? `« ${e.query} »` : e.productName || e.category}<br /><span className="text-body-secondary">{timeAgo(e.at)}</span></li>
          ))}
        </ul>
      </div></div>
    </div>
  );
}
