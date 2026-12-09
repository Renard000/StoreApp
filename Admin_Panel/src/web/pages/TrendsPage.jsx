import { useMemo, useState } from 'react';
import { PageHeader } from '../components/PageHeader';
import { ErrorState } from '../components/States';
import { AreaChart, CountUp, EmptyHint, FunnelBars, Ranking, SERIES } from '../components/TrendCharts';
import { useServices } from '../context/ServicesContext';
import { useApi } from '../hooks/useApi';
import { useDocumentTitle } from '../hooks/useDocumentTitle';
import { useLiveEvents } from '../hooks/useLive';
import { mediaUrl } from '../utils/format';

const PERIODS = [[7, '7 j'], [30, '30 j'], [90, '90 j']];

/** Tendances : ce que les clients cherchent, regardent et achètent — avec ce qui manque au catalogue. */
export default function TrendsPage() {
  useDocumentTitle('Tendances');
  const { admin } = useServices();
  const [days, setDays] = useState(30);
  const [tab, setTab] = useState('searches');
  const t = useApi((o) => admin.trends(days, o), [days]);
  useLiveEvents(() => t.reload(), ['order_paid']);

  const totals = useMemo(() => Object.fromEntries(SERIES.map((s) => [s.key, (t.data?.perDay ?? []).reduce((sum, d) => sum + (d[s.key] || 0), 0)])), [t.data]);
  const d = t.data;
  const loading = !d;

  return (
    <>
      <PageHeader
        title="Tendances"
        subtitle="Ce que les clients cherchent, regardent et achètent."
        actions={
          <div className="segmented" role="group" aria-label="Période">
            {PERIODS.map(([v, l]) => <button key={v} type="button" className={days === v ? 'is-active' : ''} onClick={() => setDays(v)}>{l}</button>)}
          </div>
        }
      />
      {t.error && <ErrorState message={t.error} onRetry={t.reload} />}

      {/* Chiffres clés */}
      <div className="row g-3 mb-3">
        {SERIES.map((s) => (
          <div className="col-6 col-xl-3" key={s.key}>
            <div className="kpi-tile" style={{ '--kpi': s.color }}>
              <span className="kpi-tile__icon"><i className={`fa-solid ${s.icon}`} /></span>
              <div className="min-w-0">
                <div className="kpi-tile__value">{loading ? <span className="skeleton skeleton--value" /> : <CountUp value={totals[s.key]} />}</div>
                <div className="kpi-tile__label">{s.label}</div>
              </div>
            </div>
          </div>
        ))}
      </div>

      <div className="row g-3 mb-3">
        <div className="col-xl-8">
          <div className="card glass-card h-100"><div className="card-body">
            <h2 className="card-title-sm">Activité par jour</h2>
            {loading ? <div className="skeleton" style={{ height: 260 }} />
              : d.perDay.length ? <AreaChart days={d.perDay} />
              : <EmptyHint icon="fa-chart-area" title="Pas encore d'activité" text="Les recherches, consultations et achats des clients connectés apparaîtront ici." />}
          </div></div>
        </div>
        <div className="col-xl-4">
          <div className="card glass-card h-100"><div className="card-body">
            <h2 className="card-title-sm">Conversion <small>clients uniques</small></h2>
            {loading ? <div className="skeleton" style={{ height: 220 }} /> : <FunnelBars funnel={d.funnel} />}
          </div></div>
        </div>
      </div>

      <div className="row g-3">
        <div className="col-xl-5">
          <div className="card glass-card h-100"><div className="card-body">
            <div className="segmented segmented--full mb-3">
              {[['searches', 'Recherches'], ['zero', 'Sans résultat'], ['cats', 'Catégories']].map(([k, l]) => (
                <button key={k} type="button" className={tab === k ? 'is-active' : ''} onClick={() => setTab(k)}>{l}{k === 'zero' && d?.zeroResultSearches.length ? <span className="dot-badge">{d.zeroResultSearches.length}</span> : null}</button>
              ))}
            </div>
            {loading ? <div className="skeleton" style={{ height: 200 }} /> : (<>
              {tab === 'searches' && <Ranking rows={d.topSearches} label="query" color="#38bdf8" empty={{ icon: 'fa-magnifying-glass', title: 'Aucune recherche', text: 'Les mots tapés par les clients apparaîtront ici.' }} />}
              {tab === 'zero' && (<>
                {d.zeroResultSearches.length > 0 && <p className="small text-body-secondary mb-2"><i className="fa-solid fa-lightbulb me-1 text-warning" />Les clients cherchent ces produits sans les trouver : une opportunité pour vos vendeurs.</p>}
                <Ranking rows={d.zeroResultSearches} label="query" color="#f87171" empty={{ icon: 'fa-circle-check', title: 'Le catalogue répond à la demande', text: 'Aucune recherche sans résultat sur la période.' }} />
              </>)}
              {tab === 'cats' && <Ranking rows={d.topCategories} label="category" color="#a78bfa" empty={{ icon: 'fa-layer-group', title: 'Aucune catégorie consultée' }} />}
            </>)}
          </div></div>
        </div>
        <div className="col-md-6 col-xl-35">
          <div className="card glass-card h-100"><div className="card-body">
            <h2 className="card-title-sm"><i className="fa-solid fa-fire text-warning me-2" />Les plus consultés</h2>
            {loading ? <div className="skeleton" style={{ height: 200 }} /> : (
              <Ranking rows={d.topViewed.map((r) => ({ ...r, img: mediaUrl(r.image) }))} label="name" image="img" color="#818cf8" empty={{ icon: 'fa-eye', title: 'Aucune consultation' }} />
            )}
          </div></div>
        </div>
        <div className="col-md-6 col-xl-35">
          <div className="card glass-card h-100"><div className="card-body">
            <h2 className="card-title-sm"><i className="fa-solid fa-trophy text-success me-2" />Les plus achetés</h2>
            {loading ? <div className="skeleton" style={{ height: 200 }} /> : (
              <Ranking rows={d.topPurchased.map((r) => ({ ...r, img: mediaUrl(r.image) }))} label="name" image="img" color="#34d399" unit=" u." empty={{ icon: 'fa-bag-shopping', title: 'Aucun achat' }} />
            )}
          </div></div>
        </div>
      </div>
    </>
  );
}
