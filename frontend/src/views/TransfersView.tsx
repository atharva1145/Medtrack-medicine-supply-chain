import { useEffect, useState } from 'react';
import { ArrowRightLeft, Sparkles, CheckCircle2, Truck, XCircle } from 'lucide-react';
import { api } from '../api';
import type { Medicine, Organization, RedistributionRecommendation, StockTransferRequest } from '../types';

export function TransfersView({ onDataChanged }: { onDataChanged: () => void }) {
  const [recommendations, setRecommendations] = useState<RedistributionRecommendation[]>([]);
  const [transfers, setTransfers] = useState<StockTransferRequest[]>([]);
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [notice, setNotice] = useState<string | null>(null);

  const load = async () => {
    const [recs, trfs, o, m] = await Promise.all([
      api.getRecommendations(),
      api.getTransfers(),
      api.getOrganizations(),
      api.getMedicines(),
    ]);
    setRecommendations(recs);
    setTransfers(trfs);
    setOrgs(o);
    setMedicines(m);
  };

  useEffect(() => {
    load();
  }, []);

  const orgName = (id: number) => orgs.find((o) => o.id === id)?.name || `Org #${id}`;
  const medName = (id: number) => {
    const m = medicines.find((x) => x.id === id);
    return m ? `${m.genericName} ${m.strength}` : `Med #${id}`;
  };

  const triggerRecommendedTransfer = async (r: RedistributionRecommendation) => {
    try {
      await api.createTransfer({
        sourceOrganizationId: r.sourceOrganizationId,
        targetOrganizationId: r.targetOrganizationId,
        medicineId: r.medicineId,
        sourceBatchId: r.sourceBatchId,
        quantity: r.recommendedTransferQty,
        priority: 'EXPIRY_REDISTRIBUTION',
        reason: r.rationale,
        requestedBy: 'EXPIRY_OPTIMIZER',
      });
      setNotice(`Created expiry-aware transfer request for ${r.recommendedTransferQty} units of ${r.medicineName}.`);
      await load();
      onDataChanged();
    } catch (e) {
      setNotice((e as Error).message);
    }
  };

  const runAction = async (fn: () => Promise<unknown>, msg: string) => {
    try {
      await fn();
      setNotice(msg);
      await load();
      onDataChanged();
    } catch (e) {
      setNotice((e as Error).message);
    }
  };

  return (
    <div className="space-y-5">
      {notice && (
        <div className="rounded-lg bg-teal-50 border border-teal-200 px-4 py-2.5 text-xs text-teal-800 flex justify-between">
          <span>{notice}</span>
          <button onClick={() => setNotice(null)} className="font-semibold underline cursor-pointer">
            Dismiss
          </button>
        </div>
      )}

      {/* Expiry-Aware Redistribution Recommendations */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-5 space-y-4">
        <div className="flex items-center justify-between">
          <div className="flex items-center gap-2">
            <Sparkles className="w-5 h-5 text-amber-500" />
            <div>
              <h3 className="text-sm font-bold text-slate-900">Expiry-Aware Redistribution Engine</h3>
              <p className="text-xs text-slate-500">
                Pairs pharmacies holding soon-to-expire surplus batches with nearby low-stock facilities
              </p>
            </div>
          </div>
          <span className="text-xs font-semibold text-amber-700 bg-amber-50 border border-amber-200 px-2.5 py-1 rounded-full">
            {recommendations.length} optimal matches
          </span>
        </div>

        <div className="grid grid-cols-1 md:grid-cols-2 gap-3">
          {recommendations.slice(0, 6).map((r, idx) => (
            <div key={idx} className="p-4 rounded-xl border border-slate-200 bg-slate-50/70 space-y-2">
              <div className="flex items-center justify-between">
                <span className="text-xs font-bold text-slate-900">
                  {r.medicineName} <span className="font-mono text-slate-500">({r.batchNumber})</span>
                </span>
                <span className="text-[11px] font-bold px-2 py-0.5 rounded bg-amber-100 text-amber-800">
                  Urgency {r.urgencyScore}
                </span>
              </div>
              <div className="text-xs text-slate-700">
                <span className="font-semibold">{r.sourceOrganizationName}</span> ({r.sourceAvailableQty} avail,{' '}
                {r.daysToExpiry}d left) &rarr; <span className="font-semibold">{r.targetOrganizationName}</span> (
                {r.targetCurrentQty} in stock)
              </div>
              <p className="text-[11px] text-slate-500">{r.rationale}</p>
              <div className="pt-1 flex items-center justify-between">
                <span className="text-[11px] font-medium text-slate-600">
                  Distance: {r.distanceKm} km &middot; Suggest: <strong>{r.recommendedTransferQty} units</strong>
                </span>
                <button
                  onClick={() => triggerRecommendedTransfer(r)}
                  className="px-3 py-1.5 bg-teal-600 hover:bg-teal-700 text-white text-xs font-semibold rounded-lg cursor-pointer"
                >
                  Request Transfer
                </button>
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Transfer Requests Table */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-x-auto">
        <div className="p-4 border-b border-slate-200 flex items-center gap-2">
          <ArrowRightLeft className="w-4 h-4 text-teal-600" />
          <h3 className="text-sm font-bold text-slate-900">Inter-Facility Stock Transfer Queue</h3>
        </div>
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 border-b border-slate-200 text-slate-600 uppercase text-[11px]">
            <tr>
              <th className="px-4 py-3">ID</th>
              <th className="px-4 py-3">Medicine & Batch</th>
              <th className="px-4 py-3">Route</th>
              <th className="px-4 py-3">Qty</th>
              <th className="px-4 py-3">Priority</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3 text-right">Workflow Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {transfers.map((t) => (
              <tr key={t.id} className="hover:bg-slate-50">
                <td className="px-4 py-3 font-mono font-semibold text-slate-700">TRF-{t.id}</td>
                <td className="px-4 py-3">
                  <div className="font-semibold text-slate-900">{medName(t.medicineId)}</div>
                  <div className="text-[11px] font-mono text-slate-500">Batch {t.batchNumber}</div>
                </td>
                <td className="px-4 py-3 text-slate-700">
                  {orgName(t.sourceOrganizationId)} &rarr; {orgName(t.targetOrganizationId)}
                </td>
                <td className="px-4 py-3 font-bold text-slate-900">{t.quantityRequested}</td>
                <td className="px-4 py-3">
                  <span className="text-[10px] px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-semibold">
                    {t.priority}
                  </span>
                </td>
                <td className="px-4 py-3">
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                      t.status === 'COMPLETED'
                        ? 'bg-emerald-50 text-emerald-700'
                        : t.status === 'REJECTED' || t.status === 'CANCELLED'
                        ? 'bg-rose-50 text-rose-700'
                        : 'bg-sky-50 text-sky-700'
                    }`}
                  >
                    {t.status}
                  </span>
                </td>
                <td className="px-4 py-3 text-right space-x-1.5">
                  {t.status === 'REQUESTED' && (
                    <>
                      <button
                        onClick={() => runAction(() => api.approveTransfer(t.id), `Approved TRF-${t.id} & reserved stock.`)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-teal-600 text-white rounded font-medium hover:bg-teal-700 cursor-pointer"
                      >
                        <CheckCircle2 className="w-3 h-3" /> Approve
                      </button>
                      <button
                        onClick={() => runAction(() => api.rejectTransfer(t.id), `Rejected TRF-${t.id}.`)}
                        className="inline-flex items-center gap-1 px-2.5 py-1 bg-rose-50 text-rose-700 rounded font-medium hover:bg-rose-100 cursor-pointer"
                      >
                        <XCircle className="w-3 h-3" /> Reject
                      </button>
                    </>
                  )}
                  {t.status === 'APPROVED' && (
                    <button
                      onClick={() => runAction(() => api.dispatchTransfer(t.id), `TRF-${t.id} dispatched in transit.`)}
                      className="inline-flex items-center gap-1 px-2.5 py-1 bg-sky-600 text-white rounded font-medium hover:bg-sky-700 cursor-pointer"
                    >
                      <Truck className="w-3 h-3" /> Dispatch
                    </button>
                  )}
                  {(t.status === 'APPROVED' || t.status === 'IN_TRANSIT') && (
                    <button
                      onClick={() =>
                        runAction(
                          () => api.completeTransfer(t.id),
                          `Completed TRF-${t.id} & created linked target batch.`
                        )
                      }
                      className="inline-flex items-center gap-1 px-2.5 py-1 bg-emerald-600 text-white rounded font-medium hover:bg-emerald-700 cursor-pointer"
                    >
                      Complete Receipt
                    </button>
                  )}
                  {t.resultingBatchId && (
                    <span className="text-[11px] font-mono text-indigo-700">Child Batch #{t.resultingBatchId}</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
}
