import { useCallback, useEffect, useRef, useState } from 'react';
import { useServices } from '../context/ServicesContext';

const DURATION_MS = 4000;
const MAX_VISIBLE = 4;
const ICONS = { success: 'fa-circle-check', danger: 'fa-circle-exclamation' };

/** Abonné (Observateur) du NotificationService : affiche les messages publiés n'importe où dans l'app. */
export function Toaster() {
  const { notifier } = useServices();
  const [toasts, setToasts] = useState([]);
  const timers = useRef(new Map());

  const dismiss = useCallback((id) => {
    clearTimeout(timers.current.get(id));
    timers.current.delete(id);
    setToasts((list) => list.filter((toast) => toast.id !== id));
  }, []);

  useEffect(() => {
    const activeTimers = timers.current;
    const unsubscribe = notifier.subscribe((toast) => {
      setToasts((list) => [...list.slice(-(MAX_VISIBLE - 1)), toast]);
      activeTimers.set(toast.id, setTimeout(() => dismiss(toast.id), DURATION_MS));
    });
    // Démontage : désabonnement + arrêt de tous les minuteurs (aucune fuite mémoire).
    return () => {
      unsubscribe();
      activeTimers.forEach(clearTimeout);
      activeTimers.clear();
    };
  }, [notifier, dismiss]);

  return (
    <div className="toast-stack" aria-live="polite">
      {toasts.map((toast) => (
        <div
          key={toast.id}
          className={`app-toast app-toast--${toast.variant}`}
          role={toast.variant === 'danger' ? 'alert' : 'status'}
        >
          <i className={`fa-solid ${ICONS[toast.variant]} app-toast__icon`} aria-hidden="true" />
          <div className="flex-grow-1">{toast.message}</div>
          <button type="button" className="btn-close btn-close-sm" aria-label="Fermer" onClick={() => dismiss(toast.id)} />
        </div>
      ))}
    </div>
  );
}
