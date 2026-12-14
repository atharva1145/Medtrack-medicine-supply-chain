import { useEffect, useState } from 'react';
import {
  Activity,
  MapPin,
  Package,
  ArrowRightLeft,
  TrendingUp,
  BookOpen,
  ShieldCheck,
  UserCheck,
  LogOut,
  Radio,
} from 'lucide-react';
import { api, getStoredUser, setAuthSession } from './api';
import type { AuthUser, DashboardSummary, DemoAccountInfo, StockAlert } from './types';
import { FinderView } from './views/FinderView';
import { InventoryView } from './views/InventoryView';
import { TransfersView } from './views/TransfersView';
import { ForecastView } from './views/ForecastView';
import { CatalogView } from './views/CatalogView';

type Tab = 'finder' | 'inventory' | 'transfers' | 'forecast' | 'catalog';

export function App() {
  const [tab, setTab] = useState<Tab>('finder');
  const [summary, setSummary] = useState<DashboardSummary | null>(null);
  const [currentUser, setCurrentUser] = useState<AuthUser | null>(() => getStoredUser());
  const [demoAccounts, setDemoAccounts] = useState<DemoAccountInfo[]>([]);
  const [showAuthMenu, setShowAuthMenu] = useState(false);
  const [liveAlertBanner, setLiveAlertBanner] = useState<StockAlert | null>(null);
  const [sseConnected, setSseConnected] = useState(false);

  const refreshSummary = async () => {
    try {
      setSummary(await api.getSummary());
    } catch {
      // Backend might still be starting
    }
  };

  useEffect(() => {
    refreshSummary();
    api.getDemoAccounts().then(setDemoAccounts).catch(() => {});
  }, []);

  useEffect(() => {
    if (typeof EventSource === 'undefined') return;
    const source = new EventSource('/api/alerts/stream');
    source.addEventListener('connected', () => setSseConnected(true));
    source.addEventListener('stock-alert', (ev) => {
      try {
        const alert = JSON.parse((ev as MessageEvent).data) as StockAlert;
        setLiveAlertBanner(alert);
        refreshSummary();
      } catch {
        // Ignore malformed SSE payload
      }
    });
    source.onerror = () => setSseConnected(false);
    return () => source.close();
  }, []);

  const handleDemoLogin = async (email: string) => {
    try {
      const res = await api.login(email, 'medtrack123');
      setCurrentUser(res.user);
      setShowAuthMenu(false);
    } catch {
      // Ignore
    }
  };

  const handleLogout = () => {
    setAuthSession(null, null);
    setCurrentUser(null);
    setShowAuthMenu(false);
  };

  const navItems: Array<{ id: Tab; label: string; icon: typeof MapPin }> = [
    { id: 'finder', label: 'Medicine Finder & OSM', icon: MapPin },
    { id: 'inventory', label: 'Batches & Traceability', icon: Package },
    { id: 'transfers', label: 'Expiry Redistribution', icon: ArrowRightLeft },
    { id: 'forecast', label: 'Forecast & Shortages', icon: TrendingUp },
    { id: 'catalog', label: 'ATC / CDSCO Catalog', icon: BookOpen },
  ];

  return (
    <div className="min-h-screen flex flex-col bg-slate-50">
      {/* Top Coordination Notice */}
      <div className="bg-slate-900 text-slate-200 text-[11px] py-1.5 px-4 flex items-center justify-between gap-2 border-b border-slate-800">
        <div className="flex items-center gap-2 mx-auto">
          <ShieldCheck className="w-3.5 h-3.5 text-teal-400 shrink-0" />
          <span>
            {summary?.platformScopeNotice ||
              'MedTrack is a supply chain coordination platform only, not a prescription validation or drug authentication authority.'}
          </span>
        </div>
        <span className="hidden sm:inline-flex items-center gap-1 text-[10px] text-slate-400">
          <Radio className={`w-3 h-3 ${sseConnected ? 'text-emerald-400' : 'text-slate-500'}`} />
          {sseConnected ? 'SSE Live' : 'SSE Idle'}
        </span>
      </div>

      {/* Main Header */}
      <header className="bg-white border-b border-slate-200 sticky top-0 z-20">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-3 flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2.5">
            <div className="w-9 h-9 rounded-lg bg-teal-600 text-white flex items-center justify-center shadow-sm">
              <Activity className="w-5 h-5" />
            </div>
            <div>
              <h1 className="text-base font-extrabold tracking-tight text-slate-900">MedTrack</h1>
              <p className="text-[11px] text-slate-500">Medicine Availability &amp; Supply Chain Network</p>
            </div>
          </div>

          <nav className="flex flex-wrap gap-1">
            {navItems.map((item) => {
              const Icon = item.icon;
              const active = tab === item.id;
              return (
                <button
                  key={item.id}
                  onClick={() => setTab(item.id)}
                  className={`flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg text-xs font-semibold transition cursor-pointer ${
                    active
                      ? 'bg-teal-600 text-white shadow-sm'
                      : 'text-slate-600 hover:bg-slate-100 hover:text-slate-900'
                  }`}
                >
                  <Icon className="w-3.5 h-3.5" />
                  {item.label}
                </button>
              );
            })}
          </nav>

          {/* JWT Role Switcher */}
          <div className="relative">
            {currentUser ? (
              <div className="flex items-center gap-2">
                <button
                  onClick={() => setShowAuthMenu(!showAuthMenu)}
                  className="flex items-center gap-1.5 px-2.5 py-1.5 rounded-lg bg-slate-100 hover:bg-slate-200 text-xs font-semibold text-slate-800 cursor-pointer"
                >
                  <UserCheck className="w-3.5 h-3.5 text-teal-600" />
                  <span>{currentUser.fullName}</span>
                  <span className="text-[10px] px-1.5 py-0.5 rounded bg-teal-100 text-teal-800">
                    {currentUser.role}
                  </span>
                </button>
                <button
                  onClick={handleLogout}
                  title="Sign out"
                  className="p-1.5 rounded-lg text-slate-500 hover:bg-slate-100 hover:text-rose-600 cursor-pointer"
                >
                  <LogOut className="w-3.5 h-3.5" />
                </button>
              </div>
            ) : (
              <button
                onClick={() => setShowAuthMenu(!showAuthMenu)}
                className="flex items-center gap-1.5 px-3 py-1.5 rounded-lg bg-slate-900 text-white text-xs font-semibold hover:bg-slate-800 cursor-pointer"
              >
                <UserCheck className="w-3.5 h-3.5" /> Sign In (JWT Role)
              </button>
            )}

            {showAuthMenu && (
              <div className="absolute right-0 mt-2 w-72 bg-white rounded-xl border border-slate-200 shadow-lg p-3 z-30 space-y-2">
                <div className="text-[11px] font-bold text-slate-700 uppercase">Select Demo Role (JWT)</div>
                <div className="space-y-1 max-h-60 overflow-y-auto">
                  {demoAccounts.map((acc) => (
                    <button
                      key={acc.id}
                      onClick={() => handleDemoLogin(acc.email)}
                      className="w-full text-left px-2.5 py-2 rounded-lg hover:bg-teal-50 border border-transparent hover:border-teal-200 text-xs cursor-pointer"
                    >
                      <div className="font-semibold text-slate-900 flex justify-between">
                        <span>{acc.fullName}</span>
                        <span className="text-[10px] font-mono text-teal-700">{acc.role}</span>
                      </div>
                      <div className="text-[11px] text-slate-500">{acc.email}</div>
                    </button>
                  ))}
                </div>
              </div>
            )}
          </div>
        </div>
      </header>

      {/* Live SSE Alert Toast */}
      {liveAlertBanner && (
        <div className="max-w-7xl w-full mx-auto px-4 sm:px-6 pt-3">
          <div className="rounded-xl bg-rose-50 border border-rose-200 px-4 py-2.5 text-xs text-rose-900 flex items-center justify-between gap-3">
            <div>
              <span className="font-bold mr-2">LIVE ALERT [{liveAlertBanner.alertType}]:</span>
              <span>{liveAlertBanner.message}</span>
            </div>
            <button onClick={() => setLiveAlertBanner(null)} className="font-semibold underline cursor-pointer shrink-0">
              Dismiss
            </button>
          </div>
        </div>
      )}

      {/* KPI Strip */}
      {summary && (
        <div className="max-w-7xl w-full mx-auto px-4 sm:px-6 pt-5">
          <div className="grid grid-cols-2 sm:grid-cols-4 lg:grid-cols-6 gap-3">
            <KpiCard label="Network Facilities" value={summary.totalOrganizations} />
            <KpiCard label="Catalog Medicines" value={summary.totalMedicines} />
            <KpiCard label="Available Units" value={summary.totalAvailableUnits.toLocaleString()} accent="text-teal-700" />
            <KpiCard label="Expiring Soon Units" value={summary.expiringSoonUnits} accent="text-amber-600" />
            <KpiCard label="Active Transfers" value={summary.activeTransfers} accent="text-sky-700" />
            <KpiCard
              label="Active Alerts"
              value={`${summary.unacknowledgedAlerts} (${summary.regionalShortageCount} regional)`}
              accent="text-rose-600"
            />
          </div>
        </div>
      )}

      {/* Active View */}
      <main className="max-w-7xl w-full mx-auto px-4 sm:px-6 py-5 flex-1">
        {tab === 'finder' && <FinderView />}
        {tab === 'inventory' && <InventoryView onDataChanged={refreshSummary} />}
        {tab === 'transfers' && <TransfersView onDataChanged={refreshSummary} />}
        {tab === 'forecast' && <ForecastView onDataChanged={refreshSummary} latestLiveAlert={liveAlertBanner} />}
        {tab === 'catalog' && <CatalogView onDataChanged={refreshSummary} />}
      </main>
    </div>
  );
}

function KpiCard({ label, value, accent = 'text-slate-900' }: { label: string; value: string | number; accent?: string }) {
  return (
    <div className="bg-white rounded-xl border border-slate-200 px-3.5 py-2.5 shadow-sm">
      <div className="text-[11px] font-medium text-slate-500">{label}</div>
      <div className={`text-base font-extrabold mt-0.5 ${accent}`}>{value}</div>
    </div>
  );
}

export default App;
