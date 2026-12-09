import { useCallback, useEffect, useState } from 'react';
import { useServices } from '../context/ServicesContext';
import { useLiveEvents } from '../hooks/useLive';
import { formatCents } from '../utils/format';
import { useLocation } from 'react-router-dom';
import { Sidebar } from './Sidebar';
import { Topbar } from './Topbar';

export function AdminLayout({ children }) {
  const [menuOpen, setMenuOpen] = useState(false);
  const { pathname } = useLocation();

  // Sur mobile, le menu se referme dès qu'on change de page.
  useEffect(() => setMenuOpen(false), [pathname]);

  // Connexion temps réel ouverte tant que l'admin est connecté ; toasts pour les événements importants, sur toutes les pages.
  const { live, notifier } = useServices();
  useEffect(() => { live.start(); return () => live.stop(); }, [live]);
  useLiveEvents((e) => {
    if (e.type === 'order_paid') notifier.success(`🛍️ ${e.data.buyerName || 'Un client'} vient d'acheter pour ${formatCents(e.data.total)}`);
    if (e.type === 'application_submitted') notifier.success(`📄 Nouveau dossier vendeur : ${e.data.storeName}`);
    if (e.type === 'refund_escalated') notifier.error(`⚖️ Litige à trancher : #${e.data.receiptNumber}`);
  }, ['order_paid', 'application_submitted', 'refund_escalated']);

  const openMenu = useCallback(() => setMenuOpen(true), []);
  const closeMenu = useCallback(() => setMenuOpen(false), []);

  return (
    <div className="admin-shell">
      <a className="visually-hidden-focusable skip-link" href="#main">Aller au contenu</a>
      <Sidebar open={menuOpen} onClose={closeMenu} />
      <div className="admin-main">
        <Topbar onOpenMenu={openMenu} />
        <main id="main" className="admin-content">{children}</main>
      </div>
    </div>
  );
}
