import type { Asset } from '../types/api';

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

export function Heatmap({ assets }: { assets: Asset[] }) {
  const items = assets.slice(0, 25);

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

  return (
    <div className="rounded-xl border border-slate-800 bg-slate-900 p-4">
      <h3 className="mb-4 text-sm font-semibold text-slate-300">
        Grid Health Heatmap
      </h3>

      {/* Legend — visible text alternative for color coding */}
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
        aria-label={`Тепловая карта состояния оборудования: ${
          items
            .map(
              (a) =>
                `${a.name} — ${riskLabel(a.criticality)} (${a.criticality})`
            )
            .join('; ')
        }. Всего элементов: ${items.length}`}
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
