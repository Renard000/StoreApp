import { useCallback, useState } from 'react';
import { useDispatch } from 'react-redux';
import { useQueryParams } from './useQueryParams';

/**
 * État commun des pages de gestion : fenêtre « nouveau », fenêtre « modifier », confirmation de suppression.
 * Création et modification vivent dans l'URL (?new=1, ?edit=<id>) : le bouton retour et le partage fonctionnent.
 * Écrit une seule fois, utilisé par toutes les pages (DRY).
 */
export function useCrudDialogs(removeThunk) {
  const dispatch = useDispatch();
  const [params, setParams] = useQueryParams();
  const [pendingDelete, setPendingDelete] = useState(null);

  const openCreate = useCallback(() => setParams({ new: 1, edit: undefined }), [setParams]);
  const openEdit = useCallback((item) => setParams({ edit: item.id, new: undefined }), [setParams]);
  const closeForm = useCallback(() => setParams({ new: undefined, edit: undefined }), [setParams]);

  const askDelete = useCallback((item) => setPendingDelete(item), []);
  const cancelDelete = useCallback(() => setPendingDelete(null), []);
  const confirmDelete = useCallback(() => {
    if (!pendingDelete) return;
    dispatch(removeThunk(pendingDelete.id)).unwrap().then(() => setPendingDelete(null), () => {});
  }, [dispatch, pendingDelete, removeThunk]);

  return {
    params,
    setParams,
    isCreating: params.new === '1',
    editingId: params.edit,
    openCreate,
    openEdit,
    closeForm,
    pendingDelete,
    askDelete,
    cancelDelete,
    confirmDelete,
  };
}
