import { memo, useCallback, useEffect, useState } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import {
  deleteProduct, fetchProducts, selectProductById, selectProducts, selectProductsError, selectProductsPages,
  selectProductsRemovingId, selectProductsRevision, selectProductsStatus, selectProductsTotal, toggleProductFlag,
} from '../../bll/store/slices/productsSlice';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { RowActions } from '../components/RowActions';
import { useCrudDialogs } from '../hooks/useCrudDialogs';
import { ImageThumb } from '../components/ImageThumb';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { Pagination } from '../components/Pagination';
import { SearchInput } from '../components/SearchInput';
import { EmptyState, ErrorState, SkeletonRows } from '../components/States';
import { useAutoFetch } from '../hooks/useAutoFetch';
import { useDebouncedValue } from '../hooks/useDebouncedValue';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatDate, formatNumber, formatPrice } from '../utils/format';
import { ProductForm } from './forms/ProductForm';

const LOW_STOCK = 5;

function StockBadge({ quantity }) {
  if (quantity === 0) return <span className="badge rounded-pill text-bg-danger-soft">Rupture</span>;
  if (quantity < LOW_STOCK) return <span className="badge rounded-pill text-bg-warning-soft">{quantity} · faible</span>;
  return <span className="badge rounded-pill text-bg-success-soft">{formatNumber(quantity)}</span>;
}

const FlagSwitch = memo(function FlagSwitch({ id, flag, checked, label, onToggle }) {
  return (
    <div className="form-check form-switch d-inline-flex m-0">
      <input
        className="form-check-input"
        type="checkbox"
        role="switch"
        checked={checked}
        onChange={(event) => onToggle(id, flag, event.target.checked)}
        aria-label={label}
      />
    </div>
  );
});

/** memo + objet immuable : seule la ligne modifiée se redessine quand on bascule un interrupteur. */
const ProductRow = memo(function ProductRow({ product, onToggle, onEdit, onDelete }) {
  return (
    <tr>
      <td>
        <div className="d-flex align-items-center gap-3 min-w-0">
          <ImageThumb src={product.images[0]} alt="" className="thumb-44" />
          <div className="min-w-0">
            <div className="fw-semibold text-truncate product-name">{product.name}</div>
            <div className="small text-body-secondary text-truncate">{product.category} › {product.subCategory}</div>
          </div>
        </div>
      </td>
      <td className="text-end text-nowrap fw-medium">{formatPrice(product.price)}</td>
      <td className="text-center"><StockBadge quantity={product.quantity} /></td>
      <td className="text-center">
        <FlagSwitch id={product.id} flag="popular" checked={product.popular} label={`Populaire : ${product.name}`} onToggle={onToggle} />
      </td>
      <td className="text-center">
        <FlagSwitch id={product.id} flag="recommend" checked={product.recommend} label={`Recommandé : ${product.name}`} onToggle={onToggle} />
      </td>
      <td className="text-end text-body-secondary small text-nowrap d-none d-lg-table-cell">{formatDate(product.createdAt)}</td>
      <td className="text-end"><RowActions item={product} label={product.name} onEdit={onEdit} onDelete={onDelete} /></td>
    </tr>
  );
});

export default function ProductsPage() {
  useDocumentTitle('Produits');
  const dispatch = useDispatch();
  const dialogs = useCrudDialogs(deleteProduct);
  const { params, setParams } = dialogs;
  const page = Math.max(1, Number.parseInt(params.page, 10) || 1);
  const query = params.q ?? '';

  // La saisie est instantanée ; la recherche part seulement après une pause.
  const [search, setSearch] = useState(query);
  const debouncedSearch = useDebouncedValue(search, 350);
  useEffect(() => {
    if (debouncedSearch.trim() !== query) setParams({ q: debouncedSearch.trim(), page: undefined });
  }, [debouncedSearch, query, setParams]);

  const revision = useSelector(selectProductsRevision);
  // abortOnChange : la requête de la page précédente est annulée si on change de page ou de recherche.
  useAutoFetch(fetchProducts, { page, q: query, revision }, { abortOnChange: true });

  const products = useSelector(selectProducts);
  const status = useSelector(selectProductsStatus);
  const error = useSelector(selectProductsError);
  const total = useSelector(selectProductsTotal);
  const pages = useSelector(selectProductsPages);
  const removingId = useSelector(selectProductsRemovingId);
  const editing = useSelector((root) => (dialogs.editingId ? selectProductById(root, dialogs.editingId) : null));

  // Le dernier produit d'une page a été supprimé : on revient à la dernière page existante.
  useEffect(() => {
    if (status === 'succeeded' && page > pages) setParams({ page: pages > 1 ? pages : undefined });
  }, [status, page, pages, setParams]);

  const onToggle = useCallback((id, flag, value) => dispatch(toggleProductFlag({ id, flag, value })), [dispatch]);
  const onPageChange = useCallback((next) => setParams({ page: next > 1 ? next : undefined }), [setParams]);
  const openForm = dialogs.openCreate;
  const handleSaved = useCallback(() => {
    if (editing) {
      dialogs.closeForm(); // modification : on reste sur la même page
      return;
    }
    setSearch(''); // ajout : retour en page 1, où le nouveau produit apparaît en premier
    setParams({ new: undefined, page: undefined, q: undefined });
  }, [editing, dialogs, setParams]);
  const retry = useCallback(() => dispatch(fetchProducts({ page, q: query, force: true })), [dispatch, page, query]);

  const loading = status === 'loading' || status === 'idle';
  const firstLoad = loading && products.length === 0;

  return (
    <>
      <PageHeader
        title="Produits"
        subtitle={`${formatNumber(total)} produit${total > 1 ? 's' : ''} dans le catalogue`}
        actions={(
          <button type="button" className="btn btn-primary" onClick={openForm}>
            <i className="fa-solid fa-plus me-2" aria-hidden="true" />Nouveau produit
          </button>
        )}
      />

      <section className="card">
        <div className="card-header-bar">
          <SearchInput value={search} onChange={setSearch} placeholder="Rechercher un produit…" />
          {loading && !firstLoad && <span className="spinner-border spinner-border-sm text-primary" role="status" aria-label="Chargement" />}
        </div>

        {status === 'failed' && <ErrorState message={error} onRetry={retry} />}
        {status !== 'failed' && !loading && products.length === 0 && (
          <EmptyState
            icon="fa-box-open"
            title={query ? 'Aucun résultat' : 'Aucun produit'}
            text={query ? `Aucun produit ne correspond à « ${query} ».` : 'Ajoutez votre premier produit au catalogue.'}
            action={query ? null : <button type="button" className="btn btn-primary btn-sm" onClick={openForm}>Nouveau produit</button>}
          />
        )}
        {status !== 'failed' && (firstLoad || products.length > 0) && (
          <>
            <div className={`table-responsive${loading && !firstLoad ? ' is-refreshing' : ''}`}>
              <table className="table table-hover align-middle mb-0">
                <thead>
                  <tr>
                    <th>Produit</th>
                    <th className="text-end">Prix</th>
                    <th className="text-center">Stock</th>
                    <th className="text-center">Populaire</th>
                    <th className="text-center">Recommandé</th>
                    <th className="text-end d-none d-lg-table-cell">Ajouté le</th>
                    <th className="text-end">Actions</th>
                  </tr>
                </thead>
                <tbody>
                  {firstLoad
                    ? <SkeletonRows rows={6} columns={7} />
                    : products.map((product) => <ProductRow key={product.id} product={product} onToggle={onToggle} onEdit={dialogs.openEdit} onDelete={dialogs.askDelete} />)}
                </tbody>
              </table>
            </div>
            <div className="card-footer-bar">
              <span className="small text-body-secondary">Page {page} sur {pages}</span>
              <Pagination page={page} pages={pages} onChange={onPageChange} />
            </div>
          </>
        )}
      </section>

      {(dialogs.isCreating || editing) && (
        <Modal title={editing ? 'Modifier le produit' : 'Nouveau produit'} onClose={dialogs.closeForm} size="modal-lg">
          <ProductForm key={editing?.id ?? 'new'} product={editing} onDone={handleSaved} onCancel={dialogs.closeForm} />
        </Modal>
      )}
      {dialogs.pendingDelete && (
        <ConfirmDialog
          title={`Supprimer « ${dialogs.pendingDelete.name} » ?`}
          message="Le produit, ses images et ses avis seront supprimés définitivement."
          loading={removingId === dialogs.pendingDelete.id}
          onConfirm={dialogs.confirmDelete}
          onCancel={dialogs.cancelDelete}
        />
      )}
    </>
  );
}
