import { memo, useEffect, useMemo, useRef, useState } from 'react';
import { formatNumber } from '../utils/format';

export const SERIES = [
  { key: 'view', label: 'Consultations', color: '#818cf8', icon: 'fa-eye' },
  { key: 'search', label: 'Recherches', color: '#38bdf8', icon: 'fa-magnifying-glass' },
  { key: 'add_to_cart', label: 'Ajouts au panier', color: '#fbbf24', icon: 'fa-cart-plus' },
  { key: 'purchase', label: 'Achats', color: '#34d399', icon: 'fa-bag-shopping' },
];

/** Compteur qui « monte » jusqu'à sa valeur (requestAnimationFrame : fluide, aucun re-rendu inutile ailleurs). */
export function CountUp({ value, duration = 900 }) {
  const [shown, setShown] = useState(0);
  useEffect(() => {
    let frame; const start = performance.now();
    const tick = (t) => {
      const p = Math.min(1, (t - start) / duration);
      setShown(Math.round(value * (1 - (1 - p) ** 3)));
      if (p < 1) frame = requestAnimationFrame(tick);
    };
    frame = requestAnimationFrame(tick);
    return () => cancelAnimationFrame(frame);
  }, [value, duration]);
  return <>{formatNumber(shown)}</>;
}

/** Courbe lissée (Catmull-Rom → Bézier) : plus agréable qu'une ligne brisée. */
function smoothPath(points) {
  if (points.length < 2) return points.length ? `M${points[0][0]},${points[0][1]}` : '';
  let d = `M${points[0][0]},${points[0][1]}`;
  for (let i = 0; i < points.length - 1; i++) {
    const [x0, y0] = points[i - 1] ?? points[i];
    const [x1, y1] = points[i];
    const [x2, y2] = points[i + 1];
    const [x3, y3] = points[i + 2] ?? points[i + 1];
    d += ` C${x1 + (x2 - x0) / 6},${y1 + (y2 - y0) / 6} ${x2 - (x3 - x1) / 6},${y2 - (y3 - y1) / 6} ${x2},${y2}`;
  }
  return d;
}

/**
 * Graphique en aires, interactif : survol = ligne verticale + infobulle du jour ;
 * les pastilles de la légende affichent / masquent chaque série.
 */
export const AreaChart = memo(function AreaChart({ days }) {
  const [hidden, setHidden] = useState(() => new Set());
  const [hover, setHover] = useState(null);
  const svgRef = useRef(null);
  const W = 760, H = 260, PX = 36, PT = 16, PB = 30;

  const series = SERIES.filter((s) => !hidden.has(s.key));
  const max = Math.max(1, ...days.flatMap((d) => series.map((s) => d[s.key] || 0)));
  const nice = Math.ceil(max / 4) * 4 || 4;
  const x = (i) => PX + (days.length === 1 ? (W - 2 * PX) / 2 : (i * (W - 2 * PX)) / (days.length - 1));
  const y = (v) => PT + (H - PT - PB) * (1 - v / nice);

  const paths = useMemo(() => series.map((s) => {
    const pts = days.map((d, i) => [x(i), y(d[s.key] || 0)]);
    const line = smoothPath(pts);
    return { ...s, line, area: `${line} L${x(days.length - 1)},${y(0)} L${x(0)},${y(0)} Z` };
  }), [days, hidden]); // eslint-disable-line react-hooks/exhaustive-deps

  const onMove = (e) => {
    const rect = svgRef.current.getBoundingClientRect();
    const px = ((e.clientX - rect.left) / rect.width) * W;
    const i = Math.round(((px - PX) / (W - 2 * PX)) * (days.length - 1));
    setHover(Math.max(0, Math.min(days.length - 1, i)));
  };
  const toggle = (key) => setHidden((h) => { const n = new Set(h); n.has(key) ? n.delete(key) : n.add(key); return n; });
  const label = (day) => new Date(`${day}T12:00:00`).toLocaleDateString('fr-CA', { day: 'numeric', month: 'short' });

  return (
    <div className="area-chart">
      <div className="chip-row mb-2">
        {SERIES.map((s) => (
          <button key={s.key} type="button" className={`chip${hidden.has(s.key) ? ' is-off' : ''}`} onClick={() => toggle(s.key)} style={{ '--chip': s.color }}>
            <span className="chip__dot" />{s.label}
          </button>
        ))}
      </div>
      <div className="area-chart__wrap">
        <svg ref={svgRef} viewBox={`0 0 ${W} ${H}`} className="w-100 d-block" onMouseMove={onMove} onMouseLeave={() => setHover(null)} role="img" aria-label="Activité par jour">
          <defs>
            {SERIES.map((s) => (
              <linearGradient key={s.key} id={`grad-${s.key}`} x1="0" x2="0" y1="0" y2="1">
                <stop offset="0%" stopColor={s.color} stopOpacity="0.45" /><stop offset="100%" stopColor={s.color} stopOpacity="0" />
              </linearGradient>
            ))}
          </defs>
          {[0, 0.25, 0.5, 0.75, 1].map((t) => (
            <g key={t}>
              <line x1={PX} x2={W - PX} y1={y(nice * t)} y2={y(nice * t)} className="chart-grid" />
              <text x={PX - 8} y={y(nice * t) + 4} textAnchor="end" className="chart-axis">{formatNumber(Math.round(nice * t))}</text>
            </g>
          ))}
          {paths.map((p) => <path key={`a-${p.key}`} d={p.area} fill={`url(#grad-${p.key})`} className="area-chart__area" />)}
          {paths.map((p) => <path key={`l-${p.key}`} d={p.line} fill="none" stroke={p.color} strokeWidth="2.5" strokeLinecap="round" className="area-chart__line" />)}
          {days.map((d, i) => (i === 0 || i === days.length - 1 || i % Math.ceil(days.length / 6) === 0) && (
            <text key={d.day} x={x(i)} y={H - 8} textAnchor="middle" className="chart-axis">{label(d.day)}</text>
          ))}
          {hover != null && (
            <g>
              <line x1={x(hover)} x2={x(hover)} y1={PT} y2={y(0)} className="area-chart__cursor" />
              {series.map((s) => <circle key={s.key} cx={x(hover)} cy={y(days[hover][s.key] || 0)} r="5" fill={s.color} stroke="#fff" strokeWidth="2" />)}
            </g>
          )}
        </svg>
        {hover != null && (
          <div className="area-chart__tip" style={{ left: `${(x(hover) / W) * 100}%` }}>
            <strong>{label(days[hover].day)}</strong>
            {series.map((s) => <div key={s.key}><span className="chip__dot" style={{ background: s.color }} />{s.label} <b>{formatNumber(days[hover][s.key] || 0)}</b></div>)}
          </div>
        )}
      </div>
    </div>
  );
});

/** Entonnoir : libellés AU-DESSUS des barres (aucun débordement), taux de passage entre étapes. */
export const FunnelBars = memo(function FunnelBars({ funnel }) {
  const steps = [
    { label: 'Ont consulté', n: funnel?.view ?? 0, color: '#818cf8', icon: 'fa-eye' },
    { label: 'Ont ajouté au panier', n: funnel?.add_to_cart ?? 0, color: '#fbbf24', icon: 'fa-cart-plus' },
    { label: 'Ont acheté', n: funnel?.purchase ?? 0, color: '#34d399', icon: 'fa-bag-shopping' },
  ];
  const top = Math.max(1, steps[0].n);
  const overall = steps[0].n ? Math.round((100 * steps[2].n) / steps[0].n) : 0;
  return (
    <div className="funnel2">
      <div className="funnel2__rate"><span><CountUp value={overall} /> %</span><small>des visiteurs achètent</small></div>
      {steps.map((s, i) => (
        <div key={s.label} className="funnel2__step">
          <div className="d-flex justify-content-between align-items-baseline gap-2">
            <span className="text-truncate"><i className={`fa-solid ${s.icon} me-2`} style={{ color: s.color }} />{s.label}</span>
            <strong><CountUp value={s.n} /></strong>
          </div>
          <div className="funnel2__track"><span style={{ width: `${Math.max(s.n ? 4 : 0, (100 * s.n) / top)}%`, background: s.color }} /></div>
          {i > 0 && <small className="funnel2__pass">{steps[i - 1].n ? `${Math.round((100 * s.n) / steps[i - 1].n)} % de l'étape précédente` : '—'}</small>}
        </div>
      ))}
    </div>
  );
});

/** Classement avec rang (or / argent / bronze), barre en dégradé, vignette facultative. */
export const Ranking = memo(function Ranking({ rows, label, value = 'n', image, color = '#818cf8', empty, unit = '' }) {
  if (!rows?.length) return <EmptyHint {...empty} />;
  const max = Math.max(...rows.map((r) => r[value] || 0), 1);
  return (
    <ol className="ranking">
      {rows.map((r, i) => (
        <li key={`${r[label]}-${i}`} style={{ animationDelay: `${i * 40}ms` }}>
          <span className={`ranking__rank rank-${i + 1}`}>{i + 1}</span>
          {image && (r[image] ? <img src={r[image]} alt="" className="ranking__img" /> : <span className="ranking__img ranking__img--empty"><i className="fa-solid fa-box" /></span>)}
          <div className="ranking__body">
            <div className="d-flex justify-content-between gap-2"><span className="text-truncate" title={r[label]}>{r[label]}</span><strong className="text-nowrap">{formatNumber(r[value])}{unit}</strong></div>
            <div className="ranking__track"><span style={{ width: `${(100 * (r[value] || 0)) / max}%`, background: `linear-gradient(90deg, ${color}, ${color}99)` }} /></div>
          </div>
        </li>
      ))}
    </ol>
  );
});

export function EmptyHint({ icon = 'fa-chart-simple', title = 'Pas encore de données', text = '' }) {
  return (
    <div className="empty-hint">
      <span className="empty-hint__icon"><i className={`fa-solid ${icon}`} /></span>
      <strong>{title}</strong>
      {text && <small>{text}</small>}
    </div>
  );
}
