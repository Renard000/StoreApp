import { memo, useCallback } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { Link } from 'react-router-dom';
import { categories, subCategories } from '../../bll/store/slices/catalogSlices';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { ImageThumb } from '../components/ImageThumb';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { RowActions } from '../components/RowActions';
import { EmptyState, ErrorState, SkeletonGrid } from '../components/States';
import { useAutoFetch } from '../hooks/useAutoFetch';
import { useCrudDialogs } from '../hooks/useCrudDialogs';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { SubCategoryForm } from './forms/SubCategoryForm';

const CategoryButton = memo(function CategoryButton({ category, active, onSelect }) {
  return (
    <button
      type="button"
      className={`category-pick${active ? ' is-active' : ''}`}
      onClick={() => onSelect(category.name)}
      aria-pressed={active}
    >
      <ImageThumb src={category.image} alt="" className="thumb-32" />
      <span className="text-truncate">{category.name}</span>
      <i className="fa-solid fa-chevron-right ms-auto" aria-hidden="true" />
    </button>
  );
});

const SubCategoryTile = memo(function SubCategoryTile({ subCategory, onEdit, onDelete }) {
  return (
    <div className="sub-tile">
      <ImageThumb src={subCategory.image} alt="" className="ratio-square" />
      <div className="d-flex align-items-center gap-1 pt-2">
        <div className="sub-tile__name text-truncate flex-grow-1" title={subCategory.name}>{subCategory.name}</div>
        <RowActions item={subCategory} label={subCategory.name} onEdit={onEdit} onDelete={onDelete} />
      </div>
    </div>
  );
});

export default function SubCategoriesPage() {
  useDocumentTitle('Sous-catégories');
  const dispatch = useDispatch();
  const dialogs = useCrudDialogs(subCategories.thunks.remove);
  const { params, setParams } = dialogs;

  useAutoFetch(categories.thunks.fetchAll);
  const categoryList = useSelector(categories.selectors.selectAll);
  const categoryStatus = useSelector(categories.selectors.selectStatus);

  // La catégorie choisie vit dans l'URL : lien partageable, conservée au rafraîchissement.
  const selected = categoryList.find((c) => c.name === params.category) ?? categoryList[0];
  const selectedName = selected?.name;

  useAutoFetch(subCategories.thunks.fetchAll, { categoryName: selectedName }, { enabled: Boolean(selectedName) });
  const subList = useSelector(subCategories.selectors.selectAll);
  const subStatus = useSelector(subCategories.selectors.selectStatus);
  const subError = useSelector(subCategories.selectors.selectError);
  const removingId = useSelector(subCategories.selectors.selectRemovingId);
  const editing = useSelector((root) => (dialogs.editingId ? subCategories.selectors.selectById(root, dialogs.editingId) : null));

  const selectCategory = useCallback((name) => setParams({ category: name }), [setParams]);
  const handleSaved = useCallback(
    (saved) => setParams({ new: undefined, edit: undefined, category: saved.categoryName }),
    [setParams],
  );
  const retry = useCallback(
    () => dispatch(subCategories.thunks.fetchAll({ categoryName: selectedName, force: true })),
    [dispatch, selectedName],
  );

  if (categoryStatus === 'succeeded' && categoryList.length === 0) {
    return (
      <>
        <PageHeader title="Sous-catégories" />
        <div className="card">
          <EmptyState icon="fa-layer-group" title="Créez d'abord une catégorie"
            text="Chaque sous-catégorie appartient à une catégorie."
            action={<Link to="/categories?new=1" className="btn btn-primary btn-sm">Nouvelle catégorie</Link>} />
        </div>
      </>
    );
  }

  let content;
  if (subStatus === 'failed') content = <ErrorState message={subError} onRetry={retry} />;
  else if (subStatus === 'loading' || subStatus === 'idle') content = <SkeletonGrid count={8} className="col-6 col-md-4 col-xxl-3" ratio="skeleton--square" />;
  else if (subList.length === 0) {
    content = <EmptyState icon="fa-sitemap" title="Aucune sous-catégorie" text={`La catégorie « ${selectedName} » n'en contient pas encore.`} />;
  } else {
    content = (
      <div className="row g-3">
        {subList.map((sub) => (
          <div key={sub.id} className="col-6 col-md-4 col-xxl-3">
            <SubCategoryTile subCategory={sub} onEdit={dialogs.openEdit} onDelete={dialogs.askDelete} />
          </div>
        ))}
      </div>
    );
  }

  return (
    <>
      <PageHeader
        title="Sous-catégories"
        subtitle="Affinez chaque catégorie pour faciliter la recherche des clients."
        actions={(
          <button type="button" className="btn btn-primary" onClick={dialogs.openCreate} disabled={!selected}>
            <i className="fa-solid fa-plus me-2" aria-hidden="true" />Nouvelle sous-catégorie
          </button>
        )}
      />

      <div className="row g-3">
        <div className="col-lg-4 col-xl-3">
          <section className="card">
            <div className="card-header-bar"><h2 className="card-title-sm">Catégories</h2></div>
            <div className="category-list">
              {categoryList.map((category) => (
                <CategoryButton key={category.id} category={category} active={category.name === selectedName} onSelect={selectCategory} />
              ))}
            </div>
          </section>
        </div>
        <div className="col-lg-8 col-xl-9">
          <section className="card">
            <div className="card-header-bar">
              <h2 className="card-title-sm">{selectedName ?? '…'}</h2>
              {subStatus === 'succeeded' && <span className="badge text-bg-light">{subList.length}</span>}
            </div>
            <div className="card-body pt-0">{content}</div>
          </section>
        </div>
      </div>

      {(dialogs.isCreating || editing) && selected && (
        <Modal title={editing ? 'Modifier la sous-catégorie' : 'Nouvelle sous-catégorie'} onClose={dialogs.closeForm}>
          <SubCategoryForm
            key={editing?.id ?? 'new'}
            subCategory={editing}
            defaultCategoryId={selected.id}
            onDone={handleSaved}
            onCancel={dialogs.closeForm}
          />
        </Modal>
      )}
      {dialogs.pendingDelete && (
        <ConfirmDialog
          title={`Supprimer « ${dialogs.pendingDelete.name} » ?`}
          message="Une sous-catégorie encore utilisée par des produits ne peut pas être supprimée."
          loading={removingId === dialogs.pendingDelete.id}
          onConfirm={dialogs.confirmDelete}
          onCancel={dialogs.cancelDelete}
        />
      )}
    </>
  );
}
