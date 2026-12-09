import { memo, useCallback } from 'react';
import { useDispatch, useSelector } from 'react-redux';
import { banners } from '../../bll/store/slices/catalogSlices';
import { ConfirmDialog } from '../components/ConfirmDialog';
import { ImageThumb } from '../components/ImageThumb';
import { Modal } from '../components/Modal';
import { PageHeader } from '../components/PageHeader';
import { RefreshButton } from '../components/RefreshButton';
import { RowActions } from '../components/RowActions';
import { EmptyState, ErrorState, SkeletonGrid } from '../components/States';
import { useAutoFetch } from '../hooks/useAutoFetch';
import { useCrudDialogs } from '../hooks/useCrudDialogs';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { formatDate } from '../utils/format';
import { BannerForm } from './forms/BannerForm';

const BannerCard = memo(function BannerCard({ banner, onEdit, onDelete }) {
  return (
    <figure className="card banner-card m-0">
      <ImageThumb src={banner.image} alt="Bannière" className="ratio-banner banner-card__img" />
      <figcaption className="card-body py-2 d-flex align-items-center justify-content-between small text-body-secondary">
        <span>Ajoutée le {formatDate(banner.createdAt)}</span>
        <RowActions item={banner} label="la bannière" onEdit={onEdit} onDelete={onDelete} />
      </figcaption>
    </figure>
  );
});

export default function BannersPage() {
  useDocumentTitle('Bannières');
  const dispatch = useDispatch();
  useAutoFetch(banners.thunks.fetchAll);

  const items = useSelector(banners.selectors.selectAll);
  const status = useSelector(banners.selectors.selectStatus);
  const error = useSelector(banners.selectors.selectError);
  const removingId = useSelector(banners.selectors.selectRemovingId);
  const dialogs = useCrudDialogs(banners.thunks.remove);
  const editing = useSelector((root) => (dialogs.editingId ? banners.selectors.selectById(root, dialogs.editingId) : null));

  const refresh = useCallback(() => dispatch(banners.thunks.fetchAll({ force: true })), [dispatch]);

  let content;
  if (status === 'failed') content = <div className="card"><ErrorState message={error} onRetry={refresh} /></div>;
  else if ((status === 'loading' || status === 'idle') && items.length === 0) content = <SkeletonGrid />;
  else if (items.length === 0) {
    content = (
      <div className="card">
        <EmptyState icon="fa-images" title="Aucune bannière" text="Les bannières s'affichent en haut de l'accueil de l'application."
          action={<button type="button" className="btn btn-primary btn-sm" onClick={dialogs.openCreate}>Ajouter une bannière</button>} />
      </div>
    );
  } else {
    content = (
      <div className="row g-3">
        {items.map((banner) => (
          <div className="col-sm-6 col-xl-4" key={banner.id}>
            <BannerCard banner={banner} onEdit={dialogs.openEdit} onDelete={dialogs.askDelete} />
          </div>
        ))}
      </div>
    );
  }

  return (
    <>
      <PageHeader
        title="Bannières"
        subtitle={`${items.length} bannière${items.length > 1 ? 's' : ''} sur l'accueil de l'application`}
        actions={(
          <>
            <RefreshButton loading={status === 'loading'} onClick={refresh} />
            <button type="button" className="btn btn-primary" onClick={dialogs.openCreate}>
              <i className="fa-solid fa-plus me-2" aria-hidden="true" />Nouvelle bannière
            </button>
          </>
        )}
      />
      {content}

      {(dialogs.isCreating || editing) && (
        <Modal title={editing ? 'Modifier la bannière' : 'Nouvelle bannière'} onClose={dialogs.closeForm}>
          <BannerForm key={editing?.id ?? 'new'} banner={editing} onDone={dialogs.closeForm} onCancel={dialogs.closeForm} />
        </Modal>
      )}
      {dialogs.pendingDelete && (
        <ConfirmDialog
          title="Supprimer la bannière ?"
          message="Elle disparaîtra de l'accueil de l'application. Cette action est définitive."
          loading={removingId === dialogs.pendingDelete.id}
          onConfirm={dialogs.confirmDelete}
          onCancel={dialogs.cancelDelete}
        />
      )}
    </>
  );
}
