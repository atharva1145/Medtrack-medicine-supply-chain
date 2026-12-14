import { useEffect, useState } from 'react';
import { TrendingUp, AlertOctagon, BellRing, RefreshCw, Check } from 'lucide-react';
import { api } from '../api';
import type { DemandForecastResponse, Medicine, Organization, RegionalShortageReport, StockAlert } from '../types';

export function ForecastView({
  onDataChanged,
  latestLiveAlert,
}: {
  onDataChanged: () => void;
  latestLiveAlert?: StockAlert | null;
}) {
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [selectedMedId, setSelectedMedId] = useState<number>(4);
  const [selectedOrgId, setSelectedOrgId] = useState<number | ''>('');
  const [forecast, setForecast] = useState<DemandForecastResponse | null>(null);
  const [shortages, setShortages] = useState<RegionalShortageReport[]>([]);
  const [alerts, setAlerts] = useState<StockAlert[]>([]);

  const loadBase = async () => {
    const [m, o, sh, al] = await Promise.all([
      api.getMedicines(),
      api.getOrganizations(),
      api.getRegionalShortages(),
      api.getAlerts(false),
    ]);
    setMedicines(m);
    setOrgs(o);
    setShortages(sh);
    setAlerts(al);
    if (m.length > 0 && !m.some((x) => x.id === selectedMedId)) {
      setSelectedMedId(m[0].id);
    }
  };

  const loadForecast = async (medId: number, orgId: number | '') => {
    const f = await api.getForecast(medId, orgId === '' ? undefined : Number(orgId));
    setForecast(f);
  };

  useEffect(() => {
    loadBase();
  }, []);

  useEffect(() => {
    if (latestLiveAlert) {
      setAlerts((prev) =>
        prev.some((a) => a.id === latestLiveAlert.id) ? prev : [latestLiveAlert, ...prev]
      );
    }
  }, [latestLiveAlert]);

  useEffect(() => {
    if (selectedMedId) {
      loadForecast(selectedMedId, selectedOrgId);
    }
  }, [selectedMedId, selectedOrgId]);

  const handleAck = async (id: number) => {
    await api.acknowledgeAlert(id);
    const al = await api.getAlerts(false);
    setAlerts(al);
    onDataChanged();
  };

  const handleScan = async () => {
    await api.scanAlerts();
    const [sh, al] = await Promise.all([api.getRegionalShortages(), api.getAlerts(false)]);
    setShortages(sh);
    setAlerts(al);
    onDataChanged();
  };

  const renderChart = (f: DemandForecastResponse) => {
    const combined = [
      ...f.historicalSeries.slice(-14).map((p) => ({ ...p, kind: 'hist' as const })),
      ...f.forecastSeries.map((p) => ({ ...p, kind: 'fcst' as const })),
    ];
    if (combined.length === 0) return null;
    const maxVal = Math.max(...combined.map((p) => p.units), 10);

    return (
      <div className="space-y-2">
        <div className="flex items-center justify-between text-xs text-slate-500">
          <span>Last 14 Days Dispensing (Teal) + Next 14 Days Exponential Forecast (Amber)</span>
          <span>Peak: {maxVal.toFixed(1)} units/day</span>
        </div>
        <div className="h-44 flex items-end gap-1 pt-4 pb-1 px-2 bg-slate-50 rounded-lg border border-slate-200">
          {combined.map((pt, i) => {
            const pct = Math.max(6, Math.round((pt.units / maxVal) * 100));
            return (
              <div key={i} className="flex-1 flex flex-col items-center group relative h-full justify-end">
                <div
                  title={`${pt.date}: ${pt.units} units (${pt.kind === 'hist' ? 'Actual' : 'Forecast'})`}
                  style={{ height: `${pct}%` }}
                  className={`w-full rounded-t transition-all ${
                    pt.kind === 'hist' ? 'bg-teal-600 hover:bg-teal-700' : 'bg-amber-400 hover:bg-amber-500'
                  }`}
                />
              </div>
            );
          })}
        </div>
      </div>
    );
  };

  return (
    <div className="space-y-5">
      {/* Demand Forecasting Section */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <TrendingUp className="w-5 h-5 text-teal-600" />
            <div>
              <h3 className="text-sm font-bold text-slate-900">Demand Forecasting & Stockout Horizon</h3>
              <p className="text-xs text-slate-500">
                Exponential smoothing + 14-day linear velocity trend on dispensing transactions
              </p>
            </div>
          </div>
          <div className="flex flex-wrap gap-2 text-xs">
            <select
              value={selectedMedId}
              onChange={(e) => setSelectedMedId(Number(e.target.value))}
              className="px-3 py-1.5 border border-slate-300 rounded-lg bg-white"
            >
              {medicines.map((m) => (
                <option key={m.id} value={m.id}>
                  {m.genericName} {m.strength} ({m.atcCode})
                </option>
              ))}
            </select>
            <select
              value={selectedOrgId}
              onChange={(e) => setSelectedOrgId(e.target.value ? Number(e.target.value) : '')}
              className="px-3 py-1.5 border border-slate-300 rounded-lg bg-white"
            >
              <option value="">All Network Facilities</option>
              {orgs
                .filter((o) => o.type !== 'DISTRIBUTOR')
                .map((o) => (
                  <option key={o.id} value={o.id}>
                    {o.name} ({o.city})
                  </option>
                ))}
            </select>
          </div>
        </div>

        {forecast && (
          <>
            <div className="grid grid-cols-2 md:grid-cols-5 gap-3">
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                <div className="text-[11px] text-slate-500">Current Stock</div>
                <div className="text-lg font-bold text-slate-900">{forecast.currentStock} units</div>
              </div>
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                <div className="text-[11px] text-slate-500">Avg Daily Demand</div>
                <div className="text-lg font-bold text-slate-900">{forecast.avgDailyDemand} / day</div>
              </div>
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                <div className="text-[11px] text-slate-500">14-Day Forecast</div>
                <div className="text-lg font-bold text-teal-700">{forecast.forecast14Day} units</div>
              </div>
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                <div className="text-[11px] text-slate-500">Days of Supply</div>
                <div className="text-lg font-bold text-slate-900">{forecast.daysOfSupplyRemaining} d</div>
              </div>
              <div className="p-3 rounded-lg bg-slate-50 border border-slate-200">
                <div className="text-[11px] text-slate-500">Reorder Suggestion</div>
                <div className="text-lg font-bold text-amber-700">{forecast.recommendedReorderQty} units</div>
              </div>
            </div>
            {renderChart(forecast)}
          </>
        )}
      </div>

      {/* Regional Shortage Detection & Live Alerts */}
      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <div className="lg:col-span-7 bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="p-4 border-b border-slate-200 flex items-center gap-2">
            <AlertOctagon className="w-4 h-4 text-rose-600" />
            <h3 className="text-sm font-bold text-slate-900">Regional Shortage Detection Radar</h3>
          </div>
          <div className="max-h-96 overflow-y-auto">
            <table className="w-full text-left text-xs">
              <thead className="bg-slate-50 border-b border-slate-200 text-slate-600 uppercase text-[11px]">
                <tr>
                  <th className="px-3 py-2.5">City</th>
                  <th className="px-3 py-2.5">Medicine</th>
                  <th className="px-3 py-2.5">City Stock</th>
                  <th className="px-3 py-2.5">Days Supply</th>
                  <th className="px-3 py-2.5">Severity</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-100">
                {shortages
                  .filter((s) => s.severity !== 'NORMAL')
                  .slice(0, 15)
                  .map((s, idx) => (
                    <tr key={idx} className="hover:bg-slate-50">
                      <td className="px-3 py-2.5 font-semibold text-slate-800">{s.city}</td>
                      <td className="px-3 py-2.5">
                        <div className="font-medium text-slate-900">{s.medicineName}</div>
                        <div className="text-[10px] text-slate-500">
                          {s.facilitiesLowOrOut}/{s.totalFacilities} facilities low/out
                        </div>
                      </td>
                      <td className="px-3 py-2.5 font-mono">{s.totalCityStock}</td>
                      <td className="px-3 py-2.5 font-semibold">{s.regionalDaysOfSupply} d</td>
                      <td className="px-3 py-2.5">
                        <span
                          className={`px-2 py-0.5 rounded-full text-[10px] font-bold ${
                            s.severity === 'CRITICAL_SHORTAGE'
                              ? 'bg-rose-100 text-rose-800'
                              : s.severity === 'SHORTAGE_ALERT'
                              ? 'bg-orange-100 text-orange-800'
                              : 'bg-amber-50 text-amber-700'
                          }`}
                        >
                          {s.severity.replace('_', ' ')}
                        </span>
                      </td>
                    </tr>
                  ))}
              </tbody>
            </table>
          </div>
        </div>

        <div className="lg:col-span-5 bg-white rounded-xl border border-slate-200 shadow-sm overflow-hidden">
          <div className="p-4 border-b border-slate-200 flex items-center justify-between">
            <div className="flex items-center gap-2">
              <BellRing className="w-4 h-4 text-amber-600" />
              <h3 className="text-sm font-bold text-slate-900">Async Supply & Expiry Alerts</h3>
            </div>
            <button
              onClick={handleScan}
              className="flex items-center gap-1 px-2.5 py-1 text-xs bg-slate-100 hover:bg-slate-200 rounded font-medium cursor-pointer"
            >
              <RefreshCw className="w-3 h-3" /> Run Scan
            </button>
          </div>
          <div className="divide-y divide-slate-100 max-h-96 overflow-y-auto">
            {alerts.map((a) => (
              <div key={a.id} className={`p-3.5 text-xs ${a.acknowledged ? 'opacity-55 bg-slate-50' : 'bg-white'}`}>
                <div className="flex items-center justify-between gap-2 mb-1">
                  <span
                    className={`px-2 py-0.5 rounded text-[10px] font-bold ${
                      a.severity === 'CRITICAL'
                        ? 'bg-rose-100 text-rose-800'
                        : a.severity === 'WARNING'
                        ? 'bg-amber-100 text-amber-800'
                        : 'bg-sky-100 text-sky-800'
                    }`}
                  >
                    {a.alertType}
                  </span>
                  {!a.acknowledged && (
                    <button
                      onClick={() => handleAck(a.id)}
                      className="flex items-center gap-1 text-[11px] text-teal-700 hover:underline font-medium cursor-pointer"
                    >
                      <Check className="w-3 h-3" /> Acknowledge
                    </button>
                  )}
                </div>
                <p className="text-slate-700">{a.message}</p>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
