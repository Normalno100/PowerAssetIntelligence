import { useEffect, useMemo, useState, useCallback, useRef } from 'react';
import { Bar, Line } from 'react-chartjs-2';
import { Chart as ChartJS, CategoryScale, LinearScale, PointElement, LineElement, BarElement, Tooltip, Legend } from 'chart.js';
import { api } from '../services/api';
import type { Asset, TelemetryRecord } from '../types/api';
import { AssetTable } from '../components/AssetTable';
import { Heatmap } from '../components/Heatmap';
import { ErrorBoundary } from '../components/ErrorBoundary';
import { LoadingState } from '../components/ui/LoadingState';
import { ErrorState } from '../components/ui/ErrorState';
import { EmptyState } from '../components/ui/EmptyState';

ChartJS.register(CategoryScale, LinearScale, PointElement, LineElement, BarElement, Tooltip, Legend);

const HEATMAP_VISIBLE_THRESHOLD = 100;

export function DashboardPage() {
  const [assets, setAssets] = useState<Asset[]>([]);
  const [telemetry, setTelemetry] = useState<TelemetryRecord[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [showAll, setShowAll] = useState(false);
  const abortRef = useRef<AbortController | null>(null);

  const loadData = useCallback(() => {
    // Cancel any in-flight request from a previous render
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;

    setLoading(true);
    setError(null);

    api.getAssets(controller.signal)
      .then((res) => {
        setAssets(res.content);
        if (res.content.length > 0) {
          return api.getTelemetry(res.content[0].id, controller.signal);
        }
        return null;
      })
      .then((telemetryRes) => {
        setTelemetry(telemetryRes?.content ?? []);
      })
      .catch((err: Error) => {
        // Ignore AbortError — it means the component was unmounted or reloaded
        if (err.name !== 'AbortError') {
          setError(err.message ?? 'Не удалось загрузить данные');
        }
      })
      .finally(() => setLoading(false));
  }, []);

  useEffect(() => {
    loadData();
    // Cleanup: abort in-flight request on unmount
    return () => abortRef.current?.abort();
  }, [loadData]);

  const telemetryChart = useMemo(() => ({
    labels: telemetry.map((t) => new Date(t.timestamp).toLocaleTimeString()),
    datasets: [
      { label: 'Temperature °C', data: telemetry.map((t) => t.temperatureCelsius), borderColor: '#f43f5e' },
      { label: 'Load %', data: telemetry.map((t) => t.loadPercent), borderColor: '#60a5fa' }
    ]
  }), [telemetry]);

  const criticalityChart = useMemo(() => {
    const groups = assets.reduce<Record<string, number>>((acc, a) => ({ ...acc, [a.criticality]: (acc[a.criticality] || 0) + 1 }), {});
    return { labels: Object.keys(groups), datasets: [{ label: 'Assets', data: Object.values(groups), backgroundColor: ['#22c55e', '#f59e0b', '#ef4444'] }] };
  }, [assets]);

  const stats = useMemo(() => [
    assets.length,
    assets.filter((a) => a.status === 'ACTIVE').length,
    assets.filter((a) => a.criticality === 'CRITICAL').length,
    new Set(assets.map((a) => a.location)).size,
  ], [assets]);

  if (loading) {
    return <LoadingState message="Загрузка дашборда…" />;
  }

  if (error) {
    return <ErrorState message={error} onRetry={loadData} />;
  }

  if (assets.length === 0) {
    return <EmptyState message="Оборудование не найдено" description="В системе пока нет зарегистрированных активов." />;
  }

  return (
    <>
      <section className="grid gap-4 md:grid-cols-4">
        {['Total Assets', 'Online', 'High Risk', 'Regions'].map((k, i) => (
          <div key={k} className="rounded-xl border border-slate-800 bg-slate-900 p-4"><p className="text-xs text-slate-400">{k}</p><p className="text-2xl font-bold">{stats[i]}</p></div>
        ))}
      </section>
      <section className="grid gap-4 lg:grid-cols-2">
        <div className="rounded-xl border border-slate-800 bg-slate-900 p-4"><h3 className="mb-2 text-sm font-semibold">Telemetry Trend</h3><Line data={telemetryChart} /></div>
        <div className="rounded-xl border border-slate-800 bg-slate-900 p-4"><h3 className="mb-2 text-sm font-semibold">Asset Criticality</h3><Bar data={criticalityChart} /></div>
      </section>
      <ErrorBoundary title="Ошибка виджета Heatmap">
        <Heatmap
          assets={assets}
          showAll={showAll}
          onToggleShowAll={() => setShowAll((prev) => !prev)}
          visibleThreshold={HEATMAP_VISIBLE_THRESHOLD}
        />
      </ErrorBoundary>
      <section>
        <h2 className="mb-2 text-sm font-semibold text-slate-300">Asset Registry</h2>
        <AssetTable assets={assets} />
      </section>
    </>
  );
}
