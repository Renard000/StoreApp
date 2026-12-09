import { memo, useCallback, useMemo, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Link } from 'react-router-dom';
import { categories } from '../../bll/store/slices/catalogSlices';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { ImageThumb } from '../components/ImageThumb';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { RefreshButton } from '../components/RefreshButton';
import { RowActions } from '../components/RowActions';
import { SearchInput } from '../components/SearchInput';
import { EmptyState, ErrorState, SkeletonRows } from '../components/States';
import { useAutoFetch } from '../hooks/useAutoFetch';
import { useCrudDialogs } from '../hooks/useCrudDialogs';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatDate } from '../utils/format';
import { CategoryForm } from './forms/CategoryForm';

const CategoryRow = memo(function CategoryRow({ category, onEdit, onDelete }) {
  return (
    <tr>
      <td>
        <div className="d-flex align-items-center gap-3">
          <ImageThumb src={category.image} alt="" className="thumb-40" />
          <span className="fw-semibold">{category.name}</span>
        </div>
      </td>
      <td className="d-none d-md-table-cell"><ImageThumb src={category.banner} alt="" className="thumb-banner-sm" /></td>
      <td className="text-body-secondary small d-none d-sm-table-cell">{formatDate(category.createdAt)}</td>
      <td className="text-end">
        <div className="d-inline-flex align-items-center gap-2">
          <Link to={`/subcategories?category=${encodeURIComponent(category.name)}`} className="btn btn-sm btn-light d-none d-lg-inline-block">
            Sous-catégories
          </Link>
          <RowActions item={category} label={category.name} onEdit={onEdit} onDelete={onDelete} />
        </div>
      </td>
    </tr>
  );
});

export default function CategoriesPage() {
  useDocumentTitle('Catégories');
  const dispatch = useDispatch();
  useAutoFetch(categories.thunks.fetchAll);

  const items = useSelector(categories.selectors.selectAll);
  const status = useSelector(categories.selectors.selectStatus);
  const error = useSelector(categories.selectors.selectError);
  const removingId = useSelector(categories.selectors.selectRemovingId);
  const dialogs = useCrudDialogs(categories.thunks.remove);
  const editing = useSelector((root) => (dialogs.editingId ? categories.selectors.selectById(root, dialogs.editingId) : null));

  const [search, setSearch] = useState('');
  const term = useDebouncedValue(search, 250);
  // Filtre recalculé seulement quand la liste ou le terme change (pas à chaque rendu).
  const filtered = useMemo(() => {
    const needle = term.trim().toLocaleLowerCase('fr');
    return needle ? items.filter((c) => c.name.toLocaleLowerCase('fr').includes(needle)) : items;
  }, [items, term]);

  const refresh = useCallback(() => dispatch(categories.thunks.fetchAll({ force: true })), [dispatch]);
  const loading = status === 'loading' || status === 'idle';

  return (
    <>
      <PageHeader
        title="Catégories"
        subtitle="Les grandes familles de produits de la marketplace."
        actions={(
          <>
            <RefreshButton loading={status === 'loading'} onClick={refresh} />
            <button type="button" className="btn btn-primary" onClick={dialogs.openCreate}>
              <i className="fa-solid fa-plus me-2" aria-hidden="true" />Nouvelle catégorie
            </button>
          </>
        )}
      />

      <section className="card">
        <div className="card-header-bar">
          <SearchInput value={search} onChange={setSearch} placeholder="Rechercher une catégorie…" />
          <span className="badge text-bg-light">{filtered.length} / {items.length}</span>
        </div>

        {status === 'failed' ? <ErrorState message={error} onRetry={refresh} /> : null}
        {status !== 'failed' && !loading && filtered.length === 0 ? (
          <EmptyState
            icon="fa-layer-group"
            title={items.length ? 'Aucun résultat' : 'Aucune catégorie'}
            text={items.length ? 'Essayez un autre mot-clé.' : 'Créez votre première catégorie.'}
            action={items.length ? null : <button type="button" className="btn btn-primary btn-sm" onClick={dialogs.openCreate}>Nouvelle catégorie</button>}
          />
        ) : null}
        {status !== 'failed' && (loading || filtered.length > 0) ? (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th>Catégorie</th>
                  <th className="d-none d-md-table-cell">Bannière</th>
                  <th className="d-none d-sm-table-cell">Ajoutée le</th>
                  <th className="text-end">Actions</th>
                </tr>
              </thead>
              <tbody>
                {loading && items.length === 0
                  ? <SkeletonRows rows={5} columns={4} />
                  : filtered.map((category) => (
                    <CategoryRow key={category.id} category={category} onEdit={dialogs.openEdit} onDelete={dialogs.askDelete} />
                  ))}
              </tbody>
            </table>
          </div>
        ) : null}
      </section>

      {(dialogs.isCreating || editing) && (
        <Modal title={editing ? 'Modifier la catégorie' : 'Nouvelle catégorie'} onClose={dialogs.closeForm} size="modal-lg">
          <CategoryForm key={editing?.id ?? 'new'} category={editing} onDone={dialogs.closeForm} onCancel={dialogs.closeForm} />
        </Modal>
      )}
      {dialogs.pendingDelete && (
        <ConfirmDialog
          title={`Supprimer « ${dialogs.pendingDelete.name} » ?`}
          message="Une catégorie qui contient encore des sous-catégories ou des produits ne peut pas être supprimée."
          loading={removingId === dialogs.pendingDelete.id}
          onConfirm={dialogs.confirmDelete}
          onCancel={dialogs.cancelDelete}
        />
      )}
    </>
  );
}
