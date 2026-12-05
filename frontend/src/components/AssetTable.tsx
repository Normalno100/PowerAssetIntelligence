import { Link } from 'react-router-dom';
import type { Asset } from '../types/api';

const RISK_LABELS: Record<string, string> = {
  CRITICAL: 'Критический',
  HIGH: 'Высокий',
  MEDIUM: 'Средний',
  LOW: 'Низкий',
};

function riskBadgeColor(criticality: string): string {
  switch (criticality) {
    case 'CRITICAL':
      return 'bg-red-600';
    case 'HIGH':
      return 'bg-amber-500';
    case 'MEDIUM':
      return 'bg-blue-500';
    default:
      return 'bg-emerald-500';
  }
}

function riskLabel(criticality: string): string {
  return RISK_LABELS[criticality] ?? criticality;
}

export function AssetTable({ assets }: { assets: Asset[] }) {
  return (
    <div className="overflow-hidden rounded-xl border border-slate-800 bg-slate-900">
      <table className="min-w-full text-sm" aria-labelledby="asset-table-heading">
        <caption id="asset-table-heading" className="sr-only">
          Таблица оборудования — состояние и уровень риска
        </caption>
        <thead className="bg-slate-800 text-left text-slate-300">
          <tr>
            <th scope="col" className="px-4 py-3">Asset</th>
            <th scope="col" className="px-4 py-3">Type</th>
            <th scope="col" className="px-4 py-3">Status</th>
            <th scope="col" className="px-4 py-3">Criticality</th>
            <th scope="col" className="px-4 py-3">Location</th>
          </tr>
        </thead>
        <tbody>
          {assets.map((asset) => (
            <tr key={asset.id} className="border-t border-slate-800">
              <td className="px-4 py-3 font-medium text-brand-50">
                <Link to={`/assets/${asset.id}`}>{asset.name}</Link>
              </td>
              <td className="px-4 py-3">{asset.type}</td>
              <td className="px-4 py-3">{asset.status}</td>
              <td className="px-4 py-3">
                <span
                  className={`inline-block me-1.5 h-2.5 w-2.5 rounded-full ${riskBadgeColor(asset.criticality)}`}
                  aria-hidden="true"
                />
                <span>{riskLabel(asset.criticality)}</span>
              </td>
              <td className="px-4 py-3">{asset.location}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
