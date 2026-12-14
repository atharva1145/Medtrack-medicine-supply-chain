import { useEffect, useState } from 'react';
import { BookOpen, ExternalLink, ShieldAlert, Upload } from 'lucide-react';
import { api } from '../api';
import type { Medicine, OpenFdaReference } from '../types';

export function CatalogView({ onDataChanged }: { onDataChanged: () => void }) {
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [search, setSearch] = useState('');
  const [openFdaRef, setOpenFdaRef] = useState<OpenFdaReference | null>(null);
  const [loadingId, setLoadingId] = useState<number | null>(null);
  const [showCsv, setShowCsv] = useState(false);
  const [csvText, setCsvText] = useState('');
  const [notice, setNotice] = useState<string | null>(null);

  const load = async (q = '') => {
    setMedicines(await api.getMedicines(q));
  };

  useEffect(() => {
    load();
  }, []);

  const handleEnrich = async (med: Medicine) => {
    setLoadingId(med.id);
    try {
      const [updated, ref] = await Promise.all([
        api.enrichOpenFda(med.id),
        api.lookupOpenFda(med.genericName),
      ]);
      setOpenFdaRef(ref);
      setMedicines((prev) => prev.map((m) => (m.id === updated.id ? updated : m)));
    } finally {
      setLoadingId(null);
    }
  };

  const handleSampleImport = async () => {
    try {
      const res = await api.importSampleCatalog();
      setNotice(`Imported ${res.importedCount} WHO ATC / CDSCO medicine(s), skipped ${res.skippedCount} duplicate(s).`);
      await load(search);
      onDataChanged();
    } catch (e) {
      setNotice((e as Error).message);
    }
  };

  const handleCustomCsvImport = async () => {
    try {
      const res = await api.importCsvCatalog(csvText);
      setNotice(`CSV import: added ${res.importedCount} medicine(s), skipped ${res.skippedCount}.`);
      setShowCsv(false);
      setCsvText('');
      await load(search);
      onDataChanged();
    } catch (e) {
      setNotice((e as Error).message);
    }
  };

  return (
    <div className="space-y-5">
      <div className="rounded-xl bg-amber-50 border border-amber-200 p-3.5 flex items-start gap-2.5 text-xs text-amber-900">
        <ShieldAlert className="w-4 h-4 text-amber-600 shrink-0 mt-0.5" />
        <div>
          <strong>Dataset &amp; Reference Scope:</strong> Standardized around <strong>WHO ATC</strong> codes and{' '}
          <strong>CDSCO</strong> public schedule/NLEM metadata. <strong>OpenFDA</strong> drug labeling queries provide US
          reference metadata only and are not an Indian availability or prescription validation source.
        </div>
      </div>

      {notice && (
        <div className="rounded-lg bg-teal-50 border border-teal-200 px-4 py-2.5 text-xs text-teal-800 flex justify-between">
          <span>{notice}</span>
          <button onClick={() => setNotice(null)} className="font-semibold underline cursor-pointer">
            Dismiss
          </button>
        </div>
      )}

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-4 flex flex-wrap gap-3 items-center justify-between">
        <div className="flex items-center gap-2">
          <BookOpen className="w-5 h-5 text-teal-600" />
          <h3 className="text-sm font-bold text-slate-900">Standardized Medicine Catalog</h3>
        </div>
        <div className="flex flex-wrap gap-2">
          <input
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            onKeyDown={(e) => e.key === 'Enter' && load(search)}
            placeholder="Search generic, brand, ATC, CDSCO..."
            className="px-3 py-1.5 text-xs border border-slate-300 rounded-lg w-56"
          />
          <button
            onClick={() => load(search)}
            className="px-3 py-1.5 bg-teal-600 text-white text-xs font-semibold rounded-lg hover:bg-teal-700 cursor-pointer"
          >
            Filter
          </button>
          <button
            onClick={handleSampleImport}
            className="flex items-center gap-1 px-3 py-1.5 bg-slate-800 text-white text-xs font-semibold rounded-lg hover:bg-slate-900 cursor-pointer"
          >
            <Upload className="w-3.5 h-3.5" /> Load Extended ATC/CDSCO
          </button>
          <button
            onClick={() => setShowCsv(!showCsv)}
            className="px-3 py-1.5 bg-slate-100 text-slate-800 text-xs font-semibold rounded-lg hover:bg-slate-200 cursor-pointer"
          >
            Paste CSV
          </button>
        </div>
      </div>

      {showCsv && (
        <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-4 space-y-2 text-xs">
          <div className="font-semibold text-slate-700">
            CSV columns: genericName,brandName,atcCode,atcClass,dosageForm,strength,manufacturer,cdscoCode,cdscoSchedule,essentialMedicine,ndcCode,storageCondition
          </div>
          <textarea
            rows={4}
            value={csvText}
            onChange={(e) => setCsvText(e.target.value)}
            placeholder="Pantoprazole,Pan-40,A02BC02,PPI,Tablet,40 mg,Alkem,CDSCO-NLEM-A02-04,Schedule H,true,0000-0000,Below 25C"
            className="w-full border border-slate-300 rounded-lg p-2 font-mono text-[11px]"
          />
          <button
            onClick={handleCustomCsvImport}
            className="px-3 py-1.5 bg-teal-600 text-white font-semibold rounded-lg hover:bg-teal-700 cursor-pointer"
          >
            Import CSV Rows
          </button>
        </div>
      )}

      {openFdaRef && (
        <div className="bg-slate-900 text-slate-100 rounded-xl p-4 text-xs space-y-1.5">
          <div className="flex items-center justify-between">
            <span className="font-bold text-teal-300">
              OpenFDA Reference Result: {openFdaRef.genericName} ({openFdaRef.sourceStatus})
            </span>
            <span className="font-mono text-slate-400">NDC: {openFdaRef.productNdc || 'N/A'}</span>
          </div>
          <p className="text-slate-300">{openFdaRef.indicationsSummary}</p>
          <p className="text-[11px] text-amber-300">{openFdaRef.disclaimer}</p>
        </div>
      )}

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 border-b border-slate-200 text-slate-600 uppercase text-[11px]">
            <tr>
              <th className="px-4 py-3">WHO ATC</th>
              <th className="px-4 py-3">Generic &amp; Brand</th>
              <th className="px-4 py-3">Form / Strength</th>
              <th className="px-4 py-3">CDSCO / NLEM</th>
              <th className="px-4 py-3">Storage</th>
              <th className="px-4 py-3 text-right">OpenFDA Ref</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {medicines.map((m) => (
              <tr key={m.id} className="hover:bg-slate-50">
                <td className="px-4 py-3 font-mono font-bold text-teal-700">{m.atcCode}</td>
                <td className="px-4 py-3">
                  <div className="font-semibold text-slate-900">{m.genericName}</div>
                  <div className="text-[11px] text-slate-500">
                    {m.brandName} &middot; {m.manufacturer}
                  </div>
                </td>
                <td className="px-4 py-3 text-slate-700">
                  {m.dosageForm} ({m.strength})
                </td>
                <td className="px-4 py-3">
                  <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-medium">
                    {m.cdscoSchedule || 'Schedule H'}
                  </span>
                  {m.essentialMedicine && (
                    <span className="ml-1.5 px-2 py-0.5 rounded bg-emerald-50 text-emerald-700 font-semibold">
                      NLEM
                    </span>
                  )}
                </td>
                <td className="px-4 py-3 text-slate-600">{m.storageCondition}</td>
                <td className="px-4 py-3 text-right">
                  <button
                    onClick={() => handleEnrich(m)}
                    disabled={loadingId === m.id}
                    className="inline-flex items-center gap-1 px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-800 rounded font-medium cursor-pointer"
                  >
                    <ExternalLink className="w-3 h-3" />
                    {loadingId === m.id ? 'Fetching...' : 'OpenFDA Ref'}
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
