import { memo, useCallback, useEffect, useRef, useState } from 'react';
import { useSelector } from 'react-redux';
import { useHistory } from 'react-router-dom';
import { selectCurrentUser } from '../../bll/store/slices/authSlice';
import { useServices } from '../context/ServicesContext';
import { useLiveEvents } from '../hooks/useLive';
import { timeAgo } from '../utils/format';
import { isMuted, playChime, setMuted } from '../utils/sound';

const ICONS = {
  application: ['fa-file-signature', 'primary'], refund: ['fa-rotate-left', 'warning'], moderation: ['fa-shield-halved', 'info'],
  deletion: ['fa-user-xmark', 'danger'], order: ['fa-bag-shopping', 'success'], account: ['fa-user-gear', 'secondary'],
};
const URGENT = ['refund', 'deletion'];

/** Où mène une notification. */
function routeOf(n) {
  const d = n.data ?? {};
  if (d.deletionId) return '/deletions';
  if (d.applicationId) return `/applications?open=${d.applicationId}`;
  if (d.refundId) return '/refunds';
  if (d.productId) return '/moderation';
  if (d.orderId) return '/live';
  return null;
}

/**
 * Cloche de l'admin : point rouge + compteur, son à chaque nouvelle notification (temps réel, SSE),
 * liste déroulante, toucher = ouvrir l'écran concerné.
 */
export const NotificationBell = memo(function NotificationBell() {
  const { admin } = useServices();
  const me = useSelector(selectCurrentUser);
  const history = useHistory();
  const [items, setItems] = useState([]);
  const [open, setOpen] = useState(false);
  const [ring, setRing] = useState(false);
  const [mute, setMute] = useState(isMuted());
  const ref = useRef(null);
  const unread = items.filter((n) => !n.read).length;

  useEffect(() => {
    const c = new AbortController();
    admin.notifications({ signal: c.signal }).then(setItems).catch(() => {});
    return () => c.abort();
  }, [admin]);

  // Nouvelle notification POUR MOI → en tête de liste, son, animation de la cloche.
  useLiveEvents((e) => {
    if (e.data.userId !== String(me?._id) || !e.data.notification) return;
    setItems((list) => [e.data.notification, ...list.filter((n) => n._id !== e.data.notification._id)].slice(0, 100));
    playChime(URGENT.includes(e.data.notification.type));
    setRing(true);
    setTimeout(() => setRing(false), 1200);
  }, ['notification']);

  // Fermer en cliquant ailleurs.
  useEffect(() => {
    if (!open) return undefined;
    const close = (e) => { if (!ref.current?.contains(e.target)) setOpen(false); };
    document.addEventListener('mousedown', close);
    return () => document.removeEventListener('mousedown', close);
  }, [open]);

  const markAll = useCallback(() => {
    setItems((list) => list.map((n) => ({ ...n, read: true })));
    admin.markNotificationsRead().catch(() => {});
  }, [admin]);

  const openItem = (n) => {
    if (!n.read) {
      setItems((list) => list.map((x) => (x._id === n._id ? { ...x, read: true } : x)));
      admin.markNotificationsRead([n._id]).catch(() => {});
    }
    const to = routeOf(n);
    setOpen(false);
    if (to) history.push(to);
  };

  return (
    <div className="notif" ref={ref}>
      <button type="button" className={`btn btn-icon notif__btn${ring ? ' is-ringing' : ''}`} onClick={() => setOpen((o) => !o)} aria-label={`Notifications (${unread} non lues)`}>
        <i className="fa-solid fa-bell" aria-hidden="true" />
        {unread > 0 && <span className="notif__badge">{unread > 99 ? '99+' : unread}</span>}
      </button>
      {open && (
        <div className="notif__panel">
          <div className="notif__head">
            <strong>Notifications</strong>
            <div className="d-flex gap-1">
              <button type="button" className="btn btn-sm btn-light" title={mute ? 'Activer le son' : 'Couper le son'}
                onClick={() => { setMuted(!mute); setMute(!mute); if (mute) setTimeout(() => playChime(), 50); }}>
                <i className={`fa-solid ${mute ? 'fa-volume-xmark' : 'fa-volume-high'}`} />
              </button>
              {unread > 0 && <button type="button" className="btn btn-sm btn-light" onClick={markAll}>Tout lire</button>}
            </div>
          </div>
          <ul className="notif__list">
            {items.length === 0 && <li className="notif__empty"><i className="fa-regular fa-bell-slash" />Aucune notification</li>}
            {items.map((n) => {
              const [icon, tone] = ICONS[n.type] ?? ['fa-bell', 'secondary'];
              return (
                <li key={n._id}>
                  <button type="button" className={`notif__item${n.read ? '' : ' is-unread'}`} onClick={() => openItem(n)}>
                    <span className={`notif__icon text-bg-${tone}`}><i className={`fa-solid ${icon}`} /></span>
                    <span className="notif__text"><strong>{n.title}</strong><small>{n.body}</small><em>{timeAgo(n.createdAt)}</em></span>
                    {!n.read && <span className="notif__dot" />}
                  </button>
                </li>
              );
            })}
          </ul>
        </div>
      )}
    </div>
  );
});
