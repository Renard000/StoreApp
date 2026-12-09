import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Avatar, StatusBadge } from '../components/Badges';
import { PageHeader } from '../components/PageHeader';
import { Pagination } from '../components/Pagination';
import { SearchInput } from '../components/SearchInput';
import { EmptyState, ErrorState, SkeletonRows } from '../components/States';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatCents, timeAgo } from '../utils/format';

export default function UsersPage() {
  useDocumentTitle('Utilisateurs');
  const { admin } = useServices();
  const [q, setQ] = useState('');
  const [role, setRole] = useState('');
  const [status, setStatus] = useState('');
  const [page, setPage] = useState(1);
  const search = useDebouncedValue(q, 300);
  const list = useApi((o) => admin.users({ q: search, role, status, page }, o), [search, role, status, page]);

  return (
    <>
      <PageHeader title="Utilisateurs" subtitle="Clients, vendeurs et administrateurs : profil, activité, statut." />
      <div className="card">
        <div className="card-body d-flex flex-wrap gap-2 align-items-center">
          <div className="flex-grow-1"><SearchInput value={q} onChange={(v) => { setQ(v); setPage(1); }} placeholder="Nom, courriel ou boutique…" /></div>
          <select className="form-select w-auto" value={role} onChange={(e) => { setRole(e.target.value); setPage(1); }} aria-label="Rôle">
            <option value="">Tous les rôles</option><option value="buyer">Clients</option><option value="vendor">Vendeurs</option><option value="admin">Admins</option>
          </select>
          <select className="form-select w-auto" value={status} onChange={(e) => { setStatus(e.target.value); setPage(1); }} aria-label="Statut">
            <option value="">Tous les statuts</option><option value="active">Actifs</option><option value="suspended">Suspendus</option><option value="banned">Fermés</option>
          </select>
        </div>
        {list.error ? <ErrorState message={list.error} onRetry={list.reload} /> : (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead><tr><th>Utilisateur</th><th>Rôle</th><th>Statut</th><th>Ville</th><th className="text-end">Commandes</th><th className="text-end">Dépensé</th><th>Vu</th></tr></thead>
              <tbody>
                {list.loading && !list.data ? <SkeletonRows columns={7} /> : list.data?.items.map((u) => (
                  <tr key={u._id}>
                    <td><Link to={`/users/${u._id}`} className="d-flex gap-2 align-items-center text-reset text-decoration-none">
                      <Avatar name={u.fullName} size={36} />
                      <span className="min-w-0"><strong className="d-block text-truncate">{u.fullName} {u.verified && <i className="fa-solid fa-circle-check text-primary" title="Vérifié" />}</strong><small className="text-body-secondary">{u.email}{u.storeName ? ` · ${u.storeName}` : ''}</small></span>
                    </Link></td>
                    <td><StatusBadge value={u.role} /></td>
                    <td><StatusBadge value={u.status ?? 'active'} /></td>
                    <td>{u.city || '—'}</td>
                    <td className="text-end">{u.stats.orders}</td>
                    <td className="text-end">{formatCents(u.stats.spent)}</td>
                    <td><small className="text-body-secondary">{timeAgo(u.lastSeenAt)}</small></td>
                  </tr>
                ))}
              </tbody>
            </table>
            {list.data?.items.length === 0 && <EmptyState icon="fa-users" title="Aucun utilisateur" text="Modifiez les filtres." />}
          </div>
        )}
        <div className="card-footer d-flex justify-content-between align-items-center">
          <small className="text-body-secondary">{list.data?.total ?? 0} utilisateur(s)</small>
          <Pagination page={page} pages={list.data?.pages ?? 1} onChange={setPage} />
        </div>
      </div>
    </>
  );
}
