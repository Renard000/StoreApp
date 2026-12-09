import { useMemo } from 'react';
import { useSelector } from 'react-redux';
import { Link } from 'react-router-dom';
import { selectCurrentUser } from '../../bll/store/slices/authSlice';
import { banners, categories } from '../../bll/store/slices/catalogSlices';
import { fetchProducts, selectProducts, selectProductsStatus, selectProductsTotal } from '../../bll/store/slices/productsSlice';
import { ImageThumb } from '../components/ImageThumb';
import { PageHeader } from '../components/PageHeader';
import { StatCard } from '../components/StatCard';
import { EmptyState, SkeletonRows } from '../components/States';
import { useAutoFetch } from '../hooks/useAutoFetch';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { firstName, formatDate, formatNumber, formatPrice } from '../utils/format';

const RECENT_COUNT = 5;
const FIRST_PAGE = { page: 1, q: '' };
const QUICK_ACTIONS = [
  { to: '/products?new=1', icon: 'fa-box-open', label: 'Ajouter un produit', tone: 'primary' },
  { to: '/categories?new=1', icon: 'fa-layer-group', label: 'Ajouter une catégorie', tone: 'violet' },
  { to: '/subcategories?new=1', icon: 'fa-sitemap', label: 'Ajouter une sous-catégorie', tone: 'teal' },
  { to: '/banners?new=1', icon: 'fa-images', label: 'Ajouter une bannière', tone: 'amber' },
];

export default function DashboardPage() {
  useDocumentTitle('Tableau de bord');
  const user = useSelector(selectCurrentUser);

  useAutoFetch(banners.thunks.fetchAll);
  useAutoFetch(categories.thunks.fetchAll);
  useAutoFetch(fetchProducts, FIRST_PAGE);

  const bannerCount = useSelector(banners.selectors.selectTotal);
  const bannerStatus = useSelector(banners.selectors.selectStatus);
  const categoryCount = useSelector(categories.selectors.selectTotal);
  const categoryStatus = useSelector(categories.selectors.selectStatus);
  const productTotal = useSelector(selectProductsTotal);
  const productStatus = useSelector(selectProductsStatus);
  const products = useSelector(selectProducts);
  const recent = useMemo(() => products.slice(0, RECENT_COUNT), [products]);
  const productsLoading = productStatus === 'loading' || productStatus === 'idle';

  return (
    <>
      <PageHeader
        title={`Bonjour, ${firstName(user?.fullName)}`}
        subtitle="Voici l'état de votre catalogue aujourd'hui."
      />

      <div className="row g-3 mb-4">
        <div className="col-sm-6 col-xl-4">
          <StatCard to="/products" icon="fa-box-open" label="Produits" tone="primary"
            value={formatNumber(productTotal)} loading={productsLoading} />
        </div>
        <div className="col-sm-6 col-xl-4">
          <StatCard to="/categories" icon="fa-layer-group" label="Catégories" tone="violet"
            value={formatNumber(categoryCount)} loading={categoryStatus === 'loading' || categoryStatus === 'idle'} />
        </div>
        <div className="col-sm-6 col-xl-4">
          <StatCard to="/banners" icon="fa-images" label="Bannières" tone="amber"
            value={formatNumber(bannerCount)} loading={bannerStatus === 'loading' || bannerStatus === 'idle'} />
        </div>
      </div>

      <div className="row g-3">
        <div className="col-xl-8">
          <section className="card h-100">
            <div className="card-header-bar">
              <h2 className="card-title-sm">Derniers produits</h2>
              <Link to="/products" className="btn btn-sm btn-light">Voir tout</Link>
            </div>
            {!productsLoading && recent.length === 0 ? (
              <EmptyState icon="fa-box-open" title="Aucun produit" text="Ajoutez votre premier produit au catalogue."
                action={<Link to="/products?new=1" className="btn btn-primary btn-sm">Ajouter un produit</Link>} />
            ) : (
              <div className="table-responsive">
                <table className="table table-hover align-middle mb-0">
                  <thead>
                    <tr><th>Produit</th><th className="text-end">Prix</th><th className="text-end">Stock</th><th className="text-end d-none d-md-table-cell">Ajouté le</th></tr>
                  </thead>
                  <tbody>
                    {productsLoading && recent.length === 0
                      ? <SkeletonRows rows={RECENT_COUNT} columns={4} />
                      : recent.map((product) => (
                        <tr key={product.id}>
                          <td>
                            <div className="d-flex align-items-center gap-3 min-w-0">
                              <ImageThumb src={product.images[0]} className="thumb-40" />
                              <div className="min-w-0">
                                <div className="fw-semibold text-truncate">{product.name}</div>
                                <div className="small text-body-secondary text-truncate">{product.category}</div>
                              </div>
                            </div>
                          </td>
                          <td className="text-end text-nowrap">{formatPrice(product.price)}</td>
                          <td className="text-end">{formatNumber(product.quantity)}</td>
                          <td className="text-end text-body-secondary small d-none d-md-table-cell">{formatDate(product.createdAt)}</td>
                        </tr>
                      ))}
                  </tbody>
                </table>
              </div>
            )}
          </section>
        </div>

        <div className="col-xl-4">
          <section className="card h-100">
            <div className="card-header-bar"><h2 className="card-title-sm">Actions rapides</h2></div>
            <div className="card-body pt-0 d-grid gap-2">
              {QUICK_ACTIONS.map((action) => (
                <Link key={action.to} to={action.to} className="quick-action">
                  <span className={`quick-action__icon tone-${action.tone}`}><i className={`fa-solid ${action.icon}`} aria-hidden="true" /></span>
                  <span className="fw-medium">{action.label}</span>
                  <i className="fa-solid fa-plus ms-auto text-body-secondary" aria-hidden="true" />
                </Link>
              ))}
            </div>
          </section>
        </div>
      </div>
    </>
  );
}
