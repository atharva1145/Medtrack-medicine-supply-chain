import { useEffect, useState } from 'react';
import { MapPin, Search, Clock, Phone, PackageCheck, AlertTriangle } from 'lucide-react';
import { api } from '../api';
import { OsmMap } from '../components/OsmMap';
import type { AvailabilityResult } from '../types';

const CITY_PRESETS: Array<{ name: string; lat: number; lng: number }> = [
  { name: 'Bengaluru', lat: 12.9716, lng: 77.5946 },
  { name: 'Mumbai', lat: 19.0544, lng: 72.8295 },
  { name: 'Delhi', lat: 28.6139, lng: 77.209 },
];

export function FinderView() {
  const [query, setQuery] = useState('Metformin');
  const [city, setCity] = useState(CITY_PRESETS[0]);
  const [radiusKm, setRadiusKm] = useState(25);
  const [results, setResults] = useState<AvailabilityResult[]>([]);
  const [selectedOrgId, setSelectedOrgId] = useState<number | null>(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const runSearch = async () => {
    setLoading(true);
    setError(null);
    try {
      const data = await api.searchAvailability(query, city.lat, city.lng, radiusKm);
      setResults(data);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    runSearch();
  }, [city, radiusKm]);

  const statusBadge = (status: AvailabilityResult['stockStatus']) => {
    if (status === 'IN_STOCK') {
      return 'bg-emerald-50 text-emerald-700 border-emerald-200';
    }
    if (status === 'EXPIRING_SURPLUS') {
      return 'bg-amber-50 text-amber-700 border-amber-200';
    }
    return 'bg-orange-50 text-orange-700 border-orange-200';
  };

  return (
    <div className="space-y-5">
      <div className="rounded-xl bg-white p-4 shadow-sm border border-slate-200">
        <div className="grid grid-cols-1 md:grid-cols-12 gap-3 items-end">
          <div className="md:col-span-5">
            <label className="block text-xs font-semibold text-slate-600 uppercase tracking-wide mb-1">
              Medicine Name, Brand, or WHO ATC Code
            </label>
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-3" />
              <input
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && runSearch()}
                placeholder="e.g. Metformin, Insulin, A10BA02, Amoxicillin..."
                className="w-full pl-9 pr-3 py-2 text-sm border border-slate-300 rounded-lg focus:outline-none focus:ring-2 focus:ring-teal-500"
              />
            </div>
          </div>

          <div className="md:col-span-3">
            <label className="block text-xs font-semibold text-slate-600 uppercase tracking-wide mb-1">
              City Region (OSM)
            </label>
            <select
              value={city.name}
              onChange={(e) => {
                const found = CITY_PRESETS.find((c) => c.name === e.target.value);
                if (found) setCity(found);
              }}
              className="w-full px-3 py-2 text-sm border border-slate-300 rounded-lg bg-white focus:outline-none focus:ring-2 focus:ring-teal-500"
            >
              {CITY_PRESETS.map((c) => (
                <option key={c.name} value={c.name}>
                  {c.name}
                </option>
              ))}
            </select>
          </div>

          <div className="md:col-span-2">
            <label className="block text-xs font-semibold text-slate-600 uppercase tracking-wide mb-1">
              Radius: {radiusKm} km
            </label>
            <input
              type="range"
              min={5}
              max={60}
              step={5}
              value={radiusKm}
              onChange={(e) => setRadiusKm(Number(e.target.value))}
              className="w-full accent-teal-600"
            />
          </div>

          <div className="md:col-span-2">
            <button
              onClick={runSearch}
              disabled={loading}
              className="w-full py-2 px-4 bg-teal-600 hover:bg-teal-700 text-white text-sm font-semibold rounded-lg transition cursor-pointer disabled:opacity-60"
            >
              {loading ? 'Searching...' : 'Find Stock'}
            </button>
          </div>
        </div>
        {error && <p className="mt-2 text-xs text-rose-600">{error}</p>}
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-12 gap-5">
        <div className="lg:col-span-7 space-y-2">
          <div className="flex items-center justify-between text-xs text-slate-600 px-1">
            <span className="font-medium flex items-center gap-1.5">
              <MapPin className="w-3.5 h-3.5 text-teal-600" />
              OpenStreetMap Live Facility Availability ({results.length} matches)
            </span>
            <div className="flex items-center gap-3">
              <span className="flex items-center gap-1">
                <span className="w-2.5 h-2.5 rounded-full bg-emerald-600 inline-block" /> In Stock
              </span>
              <span className="flex items-center gap-1">
                <span className="w-2.5 h-2.5 rounded-full bg-amber-600 inline-block" /> Expiring Surplus
              </span>
              <span className="flex items-center gap-1">
                <span className="w-2.5 h-2.5 rounded-full bg-orange-600 inline-block" /> Low Stock
              </span>
            </div>
          </div>
          <OsmMap
            center={[city.lat, city.lng]}
            radiusKm={radiusKm}
            results={results}
            selectedOrgId={selectedOrgId}
            onSelectOrg={setSelectedOrgId}
          />
        </div>

        <div className="lg:col-span-5 space-y-3 max-h-[455px] overflow-y-auto pr-1">
          {results.length === 0 ? (
            <div className="rounded-xl bg-white p-8 text-center border border-slate-200 text-slate-500 text-sm">
              No active non-expired stock found within {radiusKm} km of {city.name} for "{query}".
              Try clearing the search query or expanding the radius.
            </div>
          ) : (
            results.map((item) => (
              <div
                key={`${item.organizationId}-${item.medicineId}`}
                onClick={() => setSelectedOrgId(item.organizationId)}
                className={`rounded-xl bg-white p-4 border transition cursor-pointer shadow-sm ${
                  selectedOrgId === item.organizationId
                    ? 'border-teal-500 ring-2 ring-teal-100'
                    : 'border-slate-200 hover:border-slate-300'
                }`}
              >
                <div className="flex items-start justify-between gap-2">
                  <div>
                    <div className="text-sm font-bold text-slate-900">{item.organizationName}</div>
                    <div className="text-xs text-slate-500">
                      {item.organizationType} &middot; {item.address}, {item.city}
                    </div>
                  </div>
                  <span
                    className={`text-[11px] font-semibold px-2 py-0.5 rounded-full border whitespace-nowrap ${statusBadge(
                      item.stockStatus
                    )}`}
                  >
                    {item.stockStatus.replace('_', ' ')}
                  </span>
                </div>

                <div className="mt-3 pt-3 border-t border-slate-100 flex items-center justify-between text-xs">
                  <div>
                    <span className="font-semibold text-slate-800">
                      {item.genericName} {item.strength}
                    </span>{' '}
                    <span className="text-slate-500">({item.brandName})</span>
                    <div className="text-[11px] text-slate-500 mt-0.5">
                      ATC {item.atcCode} &middot; {item.cdscoSchedule} &middot; FEFO Exp: {item.earliestExpiry} (
                      {item.daysToEarliestExpiry}d)
                    </div>
                  </div>
                  <div className="text-right">
                    <div className="text-sm font-bold text-teal-700">{item.totalAvailable} units</div>
                    <div className="text-[11px] text-slate-500">
                      {item.distanceKm.toFixed(1)} km &middot; ₹{item.unitPriceInr.toFixed(0)}
                    </div>
                  </div>
                </div>

                <div className="mt-2 flex items-center justify-between text-[11px] text-slate-500">
                  <span className="flex items-center gap-1">
                    <Clock className="w-3 h-3" /> {item.operatingHours}
                  </span>
                  <span className="flex items-center gap-1">
                    <Phone className="w-3 h-3" /> {item.phone}
                  </span>
                  <span className="flex items-center gap-1 text-slate-600 font-medium">
                    {item.daysToEarliestExpiry <= 45 ? (
                      <AlertTriangle className="w-3 h-3 text-amber-600" />
                    ) : (
                      <PackageCheck className="w-3 h-3 text-emerald-600" />
                    )}
                    {item.batchCount} batch(es)
                  </span>
                </div>
              </div>
            ))
          )}
        </div>
      </div>
    </div>
  );
}
