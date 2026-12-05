import type { Asset } from '../types/api';

const DEFAULT_VISIBLE = 25;

const RISK_LABELS: Record<string, string> = {
  CRITICAL: 'Критический',
  HIGH: 'Высокий',
  MEDIUM: 'Средний',
  LOW: 'Низкий',
};

function riskColor(criticality: string): string {
  switch (criticality) {
    case 'CRITICAL':
      return 'bg-red-600';
    case 'HIGH':
      return 'bg-amber-500';
    default:
      return 'bg-emerald-500';
  }
}

function riskLabel(criticality: string): string {
  return RISK_LABELS[criticality] ?? criticality;
}

const LEGEND: { color: string; label: string }[] = [
  { color: 'bg-red-600', label: 'Критический' },
  { color: 'bg-amber-500', label: 'Высокий' },
  { color: 'bg-emerald-500', label: 'Низкий/Средний' },
];

export function Heatmap({
  assets,
  showAll,
  onToggleShowAll,
  visibleThreshold,
}: {
  assets: Asset[];
  showAll: boolean;
  onToggleShowAll: () => void;
  visibleThreshold: number;
}) {
  const visibleCount = showAll ? assets.length : DEFAULT_VISIBLE;
  const items = assets.slice(0, visibleCount);
  const hiddenCount = assets.length - visibleCount;
  const isNearThreshold = visibleCount >= visibleThreshold;

  function handleKeyDown(
    e: React.KeyboardEvent<HTMLDivElement>,
    index: number,
    total: number
  ) {
    let nextIndex: number | null = null;

    switch (e.key) {
      case 'ArrowRight':
        nextIndex = index < total - 1 ? index + 1 : index;
        break;
      case 'ArrowLeft':
        nextIndex = index > 0 ? index - 1 : index;
        break;
      case 'ArrowDown':
        nextIndex = index < total - 5 ? index + 5 : index;
        break;
      case 'ArrowUp':
        nextIndex = index >= 5 ? index - 5 : index;
        break;
      default:
        return;
    }

    if (nextIndex !== null && nextIndex !== index) {
      e.preventDefault();
      const siblings = e.currentTarget.parentElement?.querySelectorAll(
        '[data-heatmap-cell]'
      );
      (siblings?.[nextIndex] as HTMLElement | undefined)?.focus();
    }
  }

  const srMessage = items.length < assets.length
    ? `Показаны элементы ${visibleCount} из ${assets.length}. Скрыто ${hiddenCount} элементов.`
    : `Показаны все ${assets.length} элементов.`;

  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900 p-4">
      <div className="mb-4 flex items-center justify-between">
        <h3 className="text-sm font-semibold text-slate-300">
          Grid Health Heatmap
        </h3>

        <div className="flex items-center gap-3">
          {/* Counter — visible to all users */}
          <span className="text-xs text-slate-400">
            {hiddenCount > 0
              ? `Показаны ${visibleCount} из ${assets.length}`
              : `Показаны все ${assets.length}`}
          </span>

          {/* Toggle button — only shown when some assets are hidden */}
          {hiddenCount > 0 && (
            <button
              type="button"
              onClick={onToggleShowAll}
              className="rounded-md border border-slate-600 px-2.5 py-1 text-xs font-medium text-slate-300 transition hover:border-slate-400 hover:text-white focus:outline-none focus:ring-2 focus:ring-brand-500"
              aria-label={`Показать все ${assets.length} активов`}
            >
              Показать все
            </button>
          )}
        </div>
      </div>

      {/* Live region — announces changes to screen readers */}
      <div aria-live="polite" aria-atomic className="sr-only">
        {srMessage}
      </div>

      {/* Performance warning */}
      {isNearThreshold && visibleCount >= DEFAULT_VISIBLE && (
        <div
          className="mb-3 rounded-md border border-amber-700/50 bg-amber-950/40 px-3 py-1.5 text-xs text-amber-400"
          role="alert"
        >
          Отображается {visibleCount} элементов. Возможна задержка при большом
          количестве данных.
        </div>
      )}

      {/* Legend */}
      <ul
        className="mb-3 flex gap-4 text-xs text-slate-400"
        aria-label="Легенда цветовой шкалы"
      >
        {LEGEND.map((item) => (
          <li key={item.label} className="flex items-center gap-1.5">
            <span
              className={`inline-block h-3 w-3 rounded ${item.color}`}
              aria-hidden="true"
            />
            <span>{item.label}</span>
          </li>
        ))}
      </ul>

      {/* Grid as accessible image */}
      <div
        role="img"
        aria-label={`Тепловая карта состояния оборудования: ${items
          .map(
            (a) =>
              `${a.name} — ${riskLabel(a.criticality)} (${a.criticality})`
          )
          .join('; ')}. Всего элементов: ${items.length}`}
        className="grid grid-cols-5 gap-2"
      >
        {items.map((asset, index) => {
          const sev = riskColor(asset.criticality);
          const label = `${asset.name}, уровень риска: ${riskLabel(asset.criticality)}, критичность: ${asset.criticality}, локация: ${asset.location}`;

          return (
            <div
              key={asset.id}
              data-heatmap-cell
              role="gridcell"
              tabIndex={0}
              aria-label={label}
              className={`flex h-12 cursor-default items-center justify-center rounded text-xs font-medium text-white outline-none ring-2 ring-offset-2 ring-offset-slate-900 ring-transparent transition hover:ring-brand-500 focus:ring-brand-500 ${sev}`}
              onKeyDown={(e) => handleKeyDown(e, index, items.length)}
            >
              <span className="truncate px-1" title={label}>
                {asset.name.length > 10
                  ? asset.name.slice(0, 9) + '…'
                  : asset.name}
              </span>
            </div>
          );
        })}
      </div>
    </div>
  );
}
