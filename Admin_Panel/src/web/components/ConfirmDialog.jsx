import { Modal } from './Modal';

/** Confirmation avant une action irréversible (suppression). */
export function ConfirmDialog({ title, message, confirmLabel = 'Supprimer', loading, onConfirm, onCancel }) {
  return (
    <Modal title={title} onClose={onCancel}>
      <div className="d-flex gap-3 align-items-start mb-4">
        <span className="state-block__icon tone-danger flex-none"><i className="fa-solid fa-trash-can" aria-hidden="true" /></span>
        <p className="mb-0 pt-1">{message}</p>
      </div>
      <div className="d-flex justify-content-end gap-2">
        <button type="button" className="btn btn-light" onClick={onCancel} disabled={loading}>Annuler</button>
        <button type="button" className="btn btn-danger" onClick={onConfirm} disabled={loading} aria-busy={loading}>
          {loading && <span className="spinner-border spinner-border-sm me-2" aria-hidden="true" />}
          {confirmLabel}
        </button>
      </div>
    </Modal>
  );
}
