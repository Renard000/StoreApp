import { useEffect, useRef } from 'react';
import { createPortal } from 'react-dom';

/**
 * Fenêtre modale accessible, sans le JavaScript de Bootstrap.
 * Montage : écoute la touche Échap, bloque le défilement, place le focus.
 * Démontage : retire l'écouteur, débloque le défilement, rend le focus à l'élément d'origine.
 */
export function Modal({ title, onClose, children, size = '' }) {
  const dialogRef = useRef(null);
  const onCloseRef = useRef(onClose);

  // Toujours la dernière version de onClose, sans relancer l'effet de montage.
  useEffect(() => {
    onCloseRef.current = onClose;
  });

  useEffect(() => {
    const previouslyFocused = document.activeElement;
    const handleKeyDown = (event) => {
      if (event.key === 'Escape') onCloseRef.current();
    };

    document.addEventListener('keydown', handleKeyDown);
    document.body.classList.add('modal-open');
    dialogRef.current?.querySelector('input, select, textarea')?.focus();

    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      document.body.classList.remove('modal-open');
      previouslyFocused?.focus?.();
    };
  }, []);

  const handleBackdrop = (event) => {
    if (event.target === event.currentTarget) onCloseRef.current();
  };

  return createPortal(
    <>
      <div className="modal-backdrop show" />
      <div className="modal show d-block" role="dialog" aria-modal="true" aria-labelledby="modal-title" onMouseDown={handleBackdrop}>
        <div className={`modal-dialog modal-dialog-centered modal-dialog-scrollable ${size}`} ref={dialogRef}>
          <div className="modal-content">
            <div className="modal-header">
              <h2 className="modal-title h5" id="modal-title">{title}</h2>
              <button type="button" className="btn-close" aria-label="Fermer" onClick={() => onCloseRef.current()} />
            </div>
            <div className="modal-body">{children}</div>
          </div>
        </div>
      </div>
    </>,
    document.body,
  );
}
