import 'leaflet/dist/leaflet.css';
import L from 'leaflet';
import 'leaflet.markercluster';
import { useEffect, useMemo, useRef, useState } from 'react';
import { useHistory } from 'react-router-dom';
import { PageHeader } from '../components/PageHeader';
import { ErrorState } from '../components/States';
import { CountUp } from '../components/TrendCharts';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { formatCents, timeAgo } from '../utils/format';

const ROLES = {
  buyer: { label: 'Clients', color: '#6366f1', icon: 'fa-user' },
  vendor: { label: 'Vendeurs', color: '#10b981', icon: 'fa-store' },
  admin: { label: 'Admins', color: '#f59e0b', icon: 'fa-shield-halved' },
};
// Fonds de carte gratuits et SANS clé d'API : OpenStreetMap (couleur) et Esri (nuit, épuré, satellite).
const ESRI = 'https://server.arcgisonline.com/ArcGIS/rest/services';
const STYLES = {
  osm: { label: 'Couleur', url: 'https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', max: 19, attribution: '© OpenStreetMap' },
  dark: { label: 'Nuit', url: `${ESRI}/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}`, max: 16, attribution: 'Tuiles © Esri' },
  light: { label: 'Épuré', url: `${ESRI}/Canvas/World_Light_Gray_Base/MapServer/tile/{z}/{y}/{x}`, max: 16, attribution: 'Tuiles © Esri' },
  satellite: { label: 'Satellite', url: `${ESRI}/World_Imagery/MapServer/tile/{z}/{y}/{x}`, max: 19, attribution: 'Imagerie © Esri' },
};
const ONLINE_MS = 5 * 60 * 1000;
const escapeHtml = (s = '') => String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
const initials = (n = '') => n.trim().split(/\s+/).slice(0, 2).map((p) => p[0]?.toUpperCase() ?? '').join('') || '?';

/** Épingle HTML : pastille colorée par rôle, initiales, halo animé si l'utilisateur est en ligne. */
function pinIcon(u) {
  const role = ROLES[u.role] ?? ROLES.buyer;
  const online = u.lastSeenAt && Date.now() - new Date(u.lastSeenAt).getTime() < ONLINE_MS;
  return L.divIcon({
    className: 'map-pin-wrap',
    iconSize: [40, 48], iconAnchor: [20, 46], popupAnchor: [0, -42],
    html: `<div class="map-pin${online ? ' is-online' : ''}${u.status !== 'active' ? ' is-blocked' : ''}" style="--pin:${role.color}">
             <span class="map-pin__head">${u.role === 'vendor' ? '<i class="fa-solid fa-store"></i>' : escapeHtml(initials(u.storeName || u.fullName))}</span>
           </div>`,
  });
}

/** Groupe de points : bulle colorée selon la part de vendeurs, taille selon le nombre. */
function clusterIcon(cluster) {
  const markers = cluster.getAllChildMarkers();
  const n = markers.length;
  const vendors = markers.filter((m) => m.options.role === 'vendor').length;
  const pct = Math.round((100 * vendors) / n);
  const size = n < 10 ? 44 : n < 50 ? 54 : 64;
  return L.divIcon({
    className: 'map-cluster-wrap', iconSize: [size, size],
    html: `<div class="map-cluster" style="width:${size}px;height:${size}px;background:conic-gradient(#10b981 0 ${pct}%, #6366f1 ${pct}% 100%)"><span>${n}</span></div>`,
  });
}

/**
 * Carte vivante des utilisateurs (Leaflet + tuiles CARTO, sans clé d'API).
 * - épingles colorées par rôle, halo pour les personnes en ligne, regroupement automatique au dézoom ;
 * - chaque achat en direct : onde verte sur la carte + entrée dans le journal ; option « suivre » qui y vole ;
 * - filtres, fonds de carte, recherche d'une ville.
 */
export default function MapPage() {
  useDocumentTitle('Carte');
  const { admin, notifier } = useServices();
  const history = useHistory();
  const data = useApi((o) => admin.map(o));
  const [roles, setRoles] = useState({ buyer: true, vendor: true, admin: true });
  const [onlyOnline, setOnlyOnline] = useState(false);
  const [style, setStyle] = useState(() => (document.documentElement.getAttribute('data-bs-theme') === 'dark' ? 'dark' : 'osm'));
  const [follow, setFollow] = useState(true);
  const [sales, setSales] = useState([]);
  const containerRef = useRef(null);
  const mapRef = useRef(null);
  const tilesRef = useRef(null);
  const clusterRef = useRef(null);
  const fxRef = useRef(null);
  const fittedRef = useRef(false);
  const followRef = useRef(follow);
  followRef.current = follow;

  // ---- Cycle de vie de la carte ----
  useEffect(() => {
    const map = L.map(containerRef.current, { zoomControl: false, worldCopyJump: true, minZoom: 2, maxZoom: 19 }).setView([46.8, -71.2], 5);
    L.control.zoom({ position: 'bottomright' }).addTo(map);
    clusterRef.current = L.markerClusterGroup({ iconCreateFunction: clusterIcon, showCoverageOnHover: false, spiderfyOnMaxZoom: true, maxClusterRadius: 50 }).addTo(map);
    fxRef.current = L.layerGroup().addTo(map);
    mapRef.current = map;
    // Le conteneur peut changer de taille (menu latéral) : Leaflet doit recalculer.
    const ro = new ResizeObserver(() => map.invalidateSize());
    ro.observe(containerRef.current);
    return () => { ro.disconnect(); map.remove(); mapRef.current = null; };
  }, []);

  useEffect(() => {
    if (!mapRef.current) return;
    tilesRef.current?.remove();
    const t = STYLES[style];
    tilesRef.current = L.tileLayer(t.url, { maxZoom: 19, maxNativeZoom: t.max, attribution: t.attribution }).addTo(mapRef.current);
  }, [style]);

  const all = data.data?.users ?? [];
  const users = useMemo(() => all.filter((u) => roles[u.role] && (!onlyOnline || (u.lastSeenAt && Date.now() - new Date(u.lastSeenAt).getTime() < ONLINE_MS))), [all, roles, onlyOnline]);
  const stats = useMemo(() => ({
    buyers: all.filter((u) => u.role === 'buyer').length,
    vendors: all.filter((u) => u.role === 'vendor').length,
    online: all.filter((u) => u.lastSeenAt && Date.now() - new Date(u.lastSeenAt).getTime() < ONLINE_MS).length,
    cities: new Set(all.map((u) => (u.city || '').toLowerCase()).filter(Boolean)).size,
  }), [all]);

  // ---- Épingles ----
  useEffect(() => {
    const cluster = clusterRef.current;
    if (!cluster) return;
    cluster.clearLayers();
    const markers = users.map((u) => {
      const role = ROLES[u.role] ?? ROLES.buyer;
      const m = L.marker([u.location.lat, u.location.lng], { icon: pinIcon(u), role: u.role, riseOnHover: true });
      m.bindPopup(`
        <div class="map-card">
          <div class="map-card__head" style="--pin:${role.color}"><span class="map-card__avatar">${escapeHtml(initials(u.storeName || u.fullName))}</span>
            <div><strong>${escapeHtml(u.storeName || u.fullName)}</strong><small>${role.label.slice(0, -1)} · ${escapeHtml(u.city ?? '')}</small></div></div>
          <div class="map-card__stats"><div><b>${u.orders}</b><small>commandes</small></div><div><b>${timeAgo(u.lastSeenAt)}</b><small>vu</small></div></div>
          <button type="button" class="btn btn-sm btn-primary w-100" data-open="${u._id}">Ouvrir la fiche</button>
        </div>`, { closeButton: false, className: 'map-popup' });
      m.on('popupopen', (e) => e.popup.getElement().querySelector('[data-open]')?.addEventListener('click', () => history.push(`/users/${u._id}`)));
      return m;
    });
    cluster.addLayers(markers);
    if (!fittedRef.current && users.length && mapRef.current) {
      fittedRef.current = true;
      mapRef.current.fitBounds(L.latLngBounds(users.map((u) => [u.location.lat, u.location.lng])).pad(0.25), { maxZoom: 11 });
    }
  }, [users, history]);

  // ---- Achats en direct ----
  useLiveEvents((event) => {
    setSales((s) => [{ id: event.id, ...event.data, at: event.at }, ...s].slice(0, 12));
    const loc = event.data.location;
    if (!loc || !fxRef.current) return;
    const ripple = L.marker([loc.lat, loc.lng], {
      interactive: false,
      icon: L.divIcon({ className: 'map-ripple-wrap', iconSize: [120, 120], iconAnchor: [60, 60],
        html: `<div class="map-ripple"><span></span><span></span><span></span><b>${formatCents(event.data.total)}</b></div>` }),
    });
    fxRef.current.addLayer(ripple);
    setTimeout(() => fxRef.current?.removeLayer(ripple), 6000);
    if (followRef.current) mapRef.current?.flyTo([loc.lat, loc.lng], Math.max(mapRef.current.getZoom(), 9), { duration: 1.2 });
  }, ['order_paid']);
  useLiveEvents(() => data.reload(), ['map_updated', 'user_registered']);

  const geocode = async () => {
    try { const r = await admin.geocodeMissing(); notifier.success(`${r.queued} adresse(s) en cours de localisation (≈ 1 par seconde).`); }
    catch (e) { notifier.error(e.message); }
  };
  const fitAll = () => users.length && mapRef.current.flyToBounds(L.latLngBounds(users.map((u) => [u.location.lat, u.location.lng])).pad(0.25), { maxZoom: 11, duration: 1 });

  return (
    <>
      <PageHeader
        title="Carte des utilisateurs"
        subtitle="Où sont vos clients et vos vendeurs — et ce qu'ils achètent, en direct."
        actions={<>
          {data.data?.withoutLocation > 0 && <button type="button" className="btn btn-outline-primary" onClick={geocode}><i className="fa-solid fa-location-crosshairs me-2" />Localiser {data.data.withoutLocation} compte(s)</button>}
          <button type="button" className="btn btn-light" onClick={data.reload} title="Actualiser"><i className="fa-solid fa-rotate-right" /></button>
        </>}
      />
      {data.error && <ErrorState message={data.error} onRetry={data.reload} />}

      <div className="row g-3 mb-3">
        {[['Clients', stats.buyers, '#6366f1', 'fa-users'], ['Vendeurs', stats.vendors, '#10b981', 'fa-store'], ['En ligne', stats.online, '#22c55e', 'fa-signal'], ['Villes', stats.cities, '#f59e0b', 'fa-city']].map(([label, value, color, icon]) => (
          <div className="col-6 col-xl-3" key={label}>
            <div className="kpi-tile" style={{ '--kpi': color }}>
              <span className="kpi-tile__icon"><i className={`fa-solid ${icon}`} /></span>
              <div><div className="kpi-tile__value"><CountUp value={value} /></div><div className="kpi-tile__label">{label}</div></div>
            </div>
          </div>
        ))}
      </div>

      <div className="map-shell">
        <div ref={containerRef} className="map-shell__map" />

        {/* Panneau de contrôle flottant (verre dépoli) */}
        <div className="map-panel map-panel--controls">
          <div className="map-panel__title">Afficher</div>
          <div className="map-toggles">
          {Object.entries(ROLES).map(([k, r]) => (
            <button key={k} type="button" className={`map-toggle${roles[k] ? ' is-on' : ''}`} style={{ '--pin': r.color }} onClick={() => setRoles((s) => ({ ...s, [k]: !s[k] }))}>
              <span className="map-toggle__dot"><i className={`fa-solid ${r.icon}`} /></span>{r.label}
              <span className="ms-auto small opacity-75">{all.filter((u) => u.role === k).length}</span>
            </button>
          ))}
          </div>
          <div className="map-switches">
          <label className="form-check form-switch mt-2 mb-1 small"><input className="form-check-input" type="checkbox" checked={onlyOnline} onChange={(e) => setOnlyOnline(e.target.checked)} /> En ligne seulement</label>
          <label className="form-check form-switch mb-2 small"><input className="form-check-input" type="checkbox" checked={follow} onChange={(e) => setFollow(e.target.checked)} /> Suivre les achats</label>
          </div>
          <div className="map-panel__title">Fond de carte</div>
          <div className="segmented segmented--grid">
            {Object.entries(STYLES).map(([k, s]) => <button key={k} type="button" className={style === k ? 'is-active' : ''} onClick={() => setStyle(k)}>{s.label}</button>)}
          </div>
          <button type="button" className="btn btn-sm btn-light w-100 mt-2" onClick={fitAll}><i className="fa-solid fa-expand me-2" />Tout voir</button>
        </div>

        {/* Journal des ventes en direct */}
        <div className="map-panel map-panel--feed">
          <div className="map-panel__title d-flex align-items-center gap-2"><span className="live-dot" />Ventes en direct</div>
          {sales.length === 0 ? <p className="small mb-0 opacity-75">Chaque achat apparaîtra ici et sur la carte.</p> : (
            <ul className="map-feed">
              {sales.map((s) => (
                <li key={s.id} onClick={() => s.location && mapRef.current?.flyTo([s.location.lat, s.location.lng], 11)}>
                  <span className="map-feed__amount">{formatCents(s.total)}</span>
                  <span className="text-truncate">{s.buyerName}{s.city ? ` · ${s.city}` : ''}</span>
                  <small>{timeAgo(s.at)}</small>
                </li>
              ))}
            </ul>
          )}
        </div>

        {users.length === 0 && !data.loading && (
          <div className="map-empty"><i className="fa-solid fa-map-location-dot" /><strong>Aucun utilisateur à afficher</strong><small>Ajoutez une ville aux profils, puis « Localiser ».</small></div>
        )}
      </div>
    </>
  );
}
