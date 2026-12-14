import { useEffect, useState } from 'react';
import { Building2, Plus, GitBranch, PackagePlus, ArrowDownRight, ShieldAlert, Zap } from 'lucide-react';
import { api } from '../api';
import type { BatchTraceResponse, Medicine, MedicineBatch, Organization } from '../types';

export function InventoryView({ onDataChanged }: { onDataChanged: () => void }) {
  const [orgs, setOrgs] = useState<Organization[]>([]);
  const [medicines, setMedicines] = useState<Medicine[]>([]);
  const [batches, setBatches] = useState<MedicineBatch[]>([]);
  const [selectedOrgId, setSelectedOrgId] = useState<number | ''>('');
  const [traceBatchNumber, setTraceBatchNumber] = useState('MET-26A1');
  const [traceResult, setTraceResult] = useState<BatchTraceResponse | null>(null);
  const [recallReason, setRecallReason] = useState('Manufacturer stability / quality recall');
  const [fefoMedId, setFefoMedId] = useState<number>(1);
  const [fefoQty, setFefoQty] = useState<number>(8);
  const [showOrgForm, setShowOrgForm] = useState(false);
  const [showBatchForm, setShowBatchForm] = useState(false);
  const [feedback, setFeedback] = useState<string | null>(null);

  const [newOrg, setNewOrg] = useState({
    name: '',
    registrationNumber: '',
    type: 'PHARMACY' as Organization['type'],
    address: '',
    city: 'Bengaluru',
    state: 'Karnataka',
    phone: '',
  });

  const [newBatch, setNewBatch] = useState({
    organizationId: 1,
    medicineId: 1,
    batchNumber: '',
    manufacturedDate: new Date(Date.now() - 60 * 86400000).toISOString().slice(0, 10),
    expiryDate: new Date(Date.now() + 180 * 86400000).toISOString().slice(0, 10),
    quantity: 100,
    reorderThreshold: 25,
    unitPriceInr: 75,
  });

  const loadAll = async () => {
    const [o, m, b] = await Promise.all([
      api.getOrganizations(),
      api.getMedicines(),
      api.getBatches(selectedOrgId === '' ? undefined : Number(selectedOrgId)),
    ]);
    setOrgs(o);
    setMedicines(m);
    setBatches(b);
  };

  useEffect(() => {
    loadAll();
  }, [selectedOrgId]);

  useEffect(() => {
    runTrace('MET-26A1');
  }, []);

  const runTrace = async (batchNo: string) => {
    if (!batchNo.trim()) return;
    try {
      const res = await api.traceBatch(batchNo.trim());
      setTraceResult(res);
    } catch (e) {
      setFeedback((e as Error).message);
    }
  };

  const handleRegisterOrg = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.registerOrganization(newOrg);
      setShowOrgForm(false);
      setNewOrg({ name: '', registrationNumber: '', type: 'PHARMACY', address: '', city: 'Bengaluru', state: 'Karnataka', phone: '' });
      setFeedback('Organization registered and geocoded via OpenStreetMap.');
      await loadAll();
      onDataChanged();
    } catch (err) {
      setFeedback((err as Error).message);
    }
  };

  const handleReceiveBatch = async (e: React.FormEvent) => {
    e.preventDefault();
    try {
      await api.receiveBatch({ ...newBatch, actor: 'PHARMACY_RECEIVING_UI' });
      setShowBatchForm(false);
      setFeedback('New medicine batch received and logged to audit ledger.');
      await loadAll();
      onDataChanged();
    } catch (err) {
      setFeedback((err as Error).message);
    }
  };

  const handleDispense = async (batchId: number) => {
    try {
      await api.dispenseBatch(batchId, 5, 'COUNTER_PHARMACIST', 'Dispensed 5 units via MedTrack console');
      setFeedback('Dispensed 5 units (FEFO batch updated & audit recorded).');
      await loadAll();
      onDataChanged();
    } catch (err) {
      setFeedback((err as Error).message);
    }
  };

  const handleFefoDispense = async () => {
    const orgId = selectedOrgId === '' ? orgs[0]?.id : Number(selectedOrgId);
    if (!orgId) return;
    try {
      const res = await api.dispenseFefo(orgId, fefoMedId, fefoQty, 'FEFO_POS_DESK', 'Auto FEFO fulfillment');
      const summary = res.allocations.map((a) => `${a.batchNumber}:${a.quantityDispensed}`).join(', ');
      setFeedback(`FEFO auto-dispensed ${res.totalDispensed} units at ${orgName(orgId)} [${summary}].`);
      await loadAll();
      onDataChanged();
    } catch (err) {
      setFeedback((err as Error).message);
    }
  };

  const handleRecall = async () => {
    if (!traceBatchNumber.trim()) return;
    try {
      const res = await api.recallBatch(traceBatchNumber.trim(), recallReason, 'QUALITY_RECALL_DESK');
      setFeedback(
        `RECALL EXECUTED for ${res.batchNumber}: quarantined ${res.batchesQuarantined} batch node(s) (${res.totalUnitsQuarantined} units) across ${res.affectedOrganizationIds.length} facility/facilities.`
      );
      await Promise.all([loadAll(), runTrace(traceBatchNumber)]);
      onDataChanged();
    } catch (err) {
      setFeedback((err as Error).message);
    }
  };

  const orgName = (id: number) => orgs.find((o) => o.id === id)?.name || `Org #${id}`;
  const medLabel = (id: number) => {
    const m = medicines.find((x) => x.id === id);
    return m ? `${m.genericName} (${m.strength})` : `Med #${id}`;
  };

  return (
    <div className="space-y-5">
      {feedback && (
        <div className="rounded-lg bg-teal-50 border border-teal-200 px-4 py-2.5 text-xs text-teal-800 flex justify-between items-center">
          <span>{feedback}</span>
          <button onClick={() => setFeedback(null)} className="font-semibold underline cursor-pointer">
            Dismiss
          </button>
        </div>
      )}

      <div className="flex flex-wrap items-center justify-between gap-3 bg-white p-4 rounded-xl border border-slate-200 shadow-sm">
        <div className="flex items-center gap-3">
          <Building2 className="w-5 h-5 text-teal-600" />
          <div>
            <div className="text-sm font-bold text-slate-900">Facility Inventory &amp; Batch Ledger</div>
            <div className="text-xs text-slate-500">{orgs.length} registered pharmacies, hospitals &amp; distributors</div>
          </div>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            value={selectedOrgId}
            onChange={(e) => setSelectedOrgId(e.target.value ? Number(e.target.value) : '')}
            className="px-3 py-1.5 text-xs border border-slate-300 rounded-lg bg-white"
          >
            <option value="">All Network Facilities</option>
            {orgs.map((o) => (
              <option key={o.id} value={o.id}>
                {o.name} ({o.city})
              </option>
            ))}
          </select>
          <button
            onClick={() => setShowBatchForm(!showBatchForm)}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-teal-600 text-white text-xs font-semibold rounded-lg hover:bg-teal-700 cursor-pointer"
          >
            <PackagePlus className="w-3.5 h-3.5" /> Receive Batch
          </button>
          <button
            onClick={() => setShowOrgForm(!showOrgForm)}
            className="flex items-center gap-1.5 px-3 py-1.5 bg-slate-800 text-white text-xs font-semibold rounded-lg hover:bg-slate-900 cursor-pointer"
          >
            <Plus className="w-3.5 h-3.5" /> Register Facility
          </button>
        </div>
      </div>

      {/* FEFO Auto-Dispense Bar */}
      <div className="bg-white p-3.5 rounded-xl border border-slate-200 shadow-sm flex flex-wrap items-center justify-between gap-3 text-xs">
        <div className="flex items-center gap-2 font-semibold text-slate-800">
          <Zap className="w-4 h-4 text-teal-600" />
          <span>Facility FEFO Auto-Dispense ({selectedOrgId === '' ? orgs[0]?.name || 'Facility #1' : orgName(Number(selectedOrgId))})</span>
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <select
            value={fefoMedId}
            onChange={(e) => setFefoMedId(Number(e.target.value))}
            className="px-2.5 py-1.5 border border-slate-300 rounded-lg bg-white"
          >
            {medicines.map((m) => (
              <option key={m.id} value={m.id}>
                {m.genericName} {m.strength}
              </option>
            ))}
          </select>
          <input
            type="number"
            min={1}
            value={fefoQty}
            onChange={(e) => setFefoQty(Number(e.target.value))}
            className="w-20 px-2.5 py-1.5 border border-slate-300 rounded-lg"
          />
          <button
            onClick={handleFefoDispense}
            className="px-3 py-1.5 bg-teal-600 hover:bg-teal-700 text-white font-semibold rounded-lg cursor-pointer"
          >
            Dispense FEFO
          </button>
        </div>
      </div>

      {showOrgForm && (
        <form onSubmit={handleRegisterOrg} className="bg-white p-4 rounded-xl border border-slate-200 shadow-sm grid grid-cols-1 md:grid-cols-4 gap-3 text-xs">
          <input required placeholder="Facility Name" value={newOrg.name} onChange={(e) => setNewOrg({ ...newOrg, name: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <input required placeholder="License / Reg Number" value={newOrg.registrationNumber} onChange={(e) => setNewOrg({ ...newOrg, registrationNumber: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <select value={newOrg.type} onChange={(e) => setNewOrg({ ...newOrg, type: e.target.value as Organization['type'] })} className="border border-slate-300 rounded-lg px-3 py-2 bg-white">
            <option value="PHARMACY">PHARMACY</option>
            <option value="HOSPITAL">HOSPITAL</option>
            <option value="DISTRIBUTOR">DISTRIBUTOR</option>
          </select>
          <input required placeholder="Street Address (OSM Geocoded)" value={newOrg.address} onChange={(e) => setNewOrg({ ...newOrg, address: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <input required placeholder="City" value={newOrg.city} onChange={(e) => setNewOrg({ ...newOrg, city: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <input required placeholder="State" value={newOrg.state} onChange={(e) => setNewOrg({ ...newOrg, state: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <input placeholder="Phone" value={newOrg.phone} onChange={(e) => setNewOrg({ ...newOrg, phone: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <button type="submit" className="bg-teal-600 text-white font-semibold rounded-lg px-4 py-2 hover:bg-teal-700 cursor-pointer">
            Save &amp; Geocode
          </button>
        </form>
      )}

      {showBatchForm && (
        <form onSubmit={handleReceiveBatch} className="bg-white p-4 rounded-xl border border-slate-200 shadow-sm grid grid-cols-1 md:grid-cols-4 gap-3 text-xs">
          <select value={newBatch.organizationId} onChange={(e) => setNewBatch({ ...newBatch, organizationId: Number(e.target.value) })} className="border border-slate-300 rounded-lg px-3 py-2 bg-white">
            {orgs.map((o) => <option key={o.id} value={o.id}>{o.name}</option>)}
          </select>
          <select value={newBatch.medicineId} onChange={(e) => setNewBatch({ ...newBatch, medicineId: Number(e.target.value) })} className="border border-slate-300 rounded-lg px-3 py-2 bg-white">
            {medicines.map((m) => <option key={m.id} value={m.id}>{m.genericName} {m.strength}</option>)}
          </select>
          <input required placeholder="Batch Number (e.g. MET-26Z1)" value={newBatch.batchNumber} onChange={(e) => setNewBatch({ ...newBatch, batchNumber: e.target.value })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <input type="number" min={1} required placeholder="Quantity" value={newBatch.quantity} onChange={(e) => setNewBatch({ ...newBatch, quantity: Number(e.target.value) })} className="border border-slate-300 rounded-lg px-3 py-2" />
          <div>
            <span className="text-[10px] text-slate-500 block">Mfg Date</span>
            <input type="date" required value={newBatch.manufacturedDate} onChange={(e) => setNewBatch({ ...newBatch, manufacturedDate: e.target.value })} className="w-full border border-slate-300 rounded-lg px-3 py-1.5" />
          </div>
          <div>
            <span className="text-[10px] text-slate-500 block">Expiry Date</span>
            <input type="date" required value={newBatch.expiryDate} onChange={(e) => setNewBatch({ ...newBatch, expiryDate: e.target.value })} className="w-full border border-slate-300 rounded-lg px-3 py-1.5" />
          </div>
          <div>
            <span className="text-[10px] text-slate-500 block">Reorder Threshold</span>
            <input type="number" min={1} value={newBatch.reorderThreshold} onChange={(e) => setNewBatch({ ...newBatch, reorderThreshold: Number(e.target.value) })} className="w-full border border-slate-300 rounded-lg px-3 py-1.5" />
          </div>
          <button type="submit" className="bg-teal-600 text-white font-semibold rounded-lg px-4 py-2 hover:bg-teal-700 cursor-pointer self-end">
            Log Batch Receipt
          </button>
        </form>
      )}

      <div className="bg-white rounded-xl border border-slate-200 shadow-sm overflow-x-auto">
        <table className="w-full text-left text-xs">
          <thead className="bg-slate-50 border-b border-slate-200 text-slate-600 uppercase text-[11px]">
            <tr>
              <th className="px-4 py-3">Batch #</th>
              <th className="px-4 py-3">Facility</th>
              <th className="px-4 py-3">Medicine</th>
              <th className="px-4 py-3">Expiry</th>
              <th className="px-4 py-3">Available / Reserved</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3 text-right">Actions</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-100">
            {batches.map((b) => (
              <tr key={b.id} className="hover:bg-slate-50">
                <td className="px-4 py-3 font-mono font-semibold text-slate-900">
                  <button
                    onClick={() => {
                      setTraceBatchNumber(b.batchNumber);
                      runTrace(b.batchNumber);
                    }}
                    className="text-teal-700 hover:underline cursor-pointer"
                  >
                    {b.batchNumber}
                  </button>
                  {b.parentBatchId && (
                    <span className="ml-1.5 text-[10px] bg-indigo-50 text-indigo-700 px-1.5 py-0.5 rounded">
                      Split #{b.parentBatchId}
                    </span>
                  )}
                </td>
                <td className="px-4 py-3 text-slate-700">{orgName(b.organizationId)}</td>
                <td className="px-4 py-3 font-medium text-slate-800">{medLabel(b.medicineId)}</td>
                <td className="px-4 py-3 text-slate-600">{b.expiryDate}</td>
                <td className="px-4 py-3">
                  <span className="font-bold text-slate-900">{b.quantityAvailable}</span>
                  {b.quantityReserved > 0 && <span className="text-slate-500"> ({b.quantityReserved} rsv)</span>}
                </td>
                <td className="px-4 py-3">
                  <span
                    className={`px-2 py-0.5 rounded-full text-[10px] font-semibold ${
                      b.status === 'ACTIVE'
                        ? 'bg-emerald-50 text-emerald-700'
                        : b.status === 'EXPIRING_SOON'
                        ? 'bg-amber-50 text-amber-700'
                        : 'bg-rose-100 text-rose-800'
                    }`}
                  >
                    {b.status}
                  </span>
                </td>
                <td className="px-4 py-3 text-right space-x-2">
                  <button
                    onClick={() => handleDispense(b.id)}
                    disabled={b.quantityAvailable < 5 || b.status === 'QUARANTINED'}
                    className="px-2.5 py-1 bg-slate-100 hover:bg-slate-200 text-slate-700 rounded font-medium disabled:opacity-40 cursor-pointer"
                  >
                    Dispense 5
                  </button>
                  <button
                    onClick={() => {
                      setTraceBatchNumber(b.batchNumber);
                      runTrace(b.batchNumber);
                    }}
                    className="px-2.5 py-1 bg-teal-50 hover:bg-teal-100 text-teal-700 rounded font-medium cursor-pointer"
                  >
                    Trace
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {/* Batch-Level Traceability, Recall Quarantine & Audit History */}
      <div className="bg-white rounded-xl border border-slate-200 shadow-sm p-5 space-y-4">
        <div className="flex flex-wrap items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <GitBranch className="w-5 h-5 text-teal-600" />
            <div>
              <h3 className="text-sm font-bold text-slate-900">Batch-Level Traceability, Recall &amp; Audit Ledger</h3>
              <p className="text-xs text-slate-500">
                Full chain-of-custody across distributor origin, split transfers, recall quarantine, and dispensing
              </p>
            </div>
          </div>
          <div className="flex flex-wrap gap-2">
            <input
              value={traceBatchNumber}
              onChange={(e) => setTraceBatchNumber(e.target.value)}
              placeholder="Enter Batch Number..."
              className="px-3 py-1.5 text-xs border border-slate-300 rounded-lg font-mono"
            />
            <button
              onClick={() => runTrace(traceBatchNumber)}
              className="px-3 py-1.5 bg-teal-600 text-white text-xs font-semibold rounded-lg hover:bg-teal-700 cursor-pointer"
            >
              Trace Lineage
            </button>
          </div>
        </div>

        {/* Recall Quarantine Action Bar */}
        <div className="rounded-lg bg-rose-50/70 border border-rose-200 p-3 flex flex-wrap items-center justify-between gap-2 text-xs">
          <div className="flex items-center gap-2 text-rose-900 font-semibold">
            <ShieldAlert className="w-4 h-4 text-rose-600" />
            <span>Propagate Recall Quarantine across all split nodes for {traceBatchNumber || 'batch'}</span>
          </div>
          <div className="flex flex-wrap items-center gap-2">
            <input
              value={recallReason}
              onChange={(e) => setRecallReason(e.target.value)}
              placeholder="Recall reason..."
              className="px-2.5 py-1.5 border border-rose-200 bg-white rounded-lg w-64"
            />
            <button
              onClick={handleRecall}
              className="px-3 py-1.5 bg-rose-600 hover:bg-rose-700 text-white font-semibold rounded-lg cursor-pointer"
            >
              Recall &amp; Quarantine
            </button>
          </div>
        </div>

        {traceResult && (
          <div className="grid grid-cols-1 lg:grid-cols-12 gap-4">
            <div className="lg:col-span-5 space-y-2.5">
              <div className="text-xs font-semibold text-slate-700">
                Custody Nodes for <span className="font-mono text-teal-700">{traceResult.batchNumber}</span> —{' '}
                {traceResult.medicineName}
              </div>
              {traceResult.batches.map((node) => (
                <div key={node.batch.id} className="p-3 rounded-lg border border-slate-200 bg-slate-50 text-xs">
                  <div className="flex items-center justify-between font-semibold text-slate-800">
                    <span>{node.organizationName}</span>
                    <span className="text-[11px] font-mono text-slate-500">
                      Batch #{node.batch.id} &middot; {node.batch.status}
                    </span>
                  </div>
                  <div className="text-slate-500 mt-0.5">
                    {node.organizationCity} &middot; Available: <strong>{node.batch.quantityAvailable}</strong> /{' '}
                    Initial: {node.batch.quantityInitial}
                  </div>
                  {node.batch.parentBatchId && (
                    <div className="mt-1 flex items-center gap-1 text-[11px] text-indigo-700 font-medium">
                      <ArrowDownRight className="w-3.5 h-3.5" /> Redistributed from Parent Batch #{node.batch.parentBatchId}
                    </div>
                  )}
                </div>
              ))}
            </div>

            <div className="lg:col-span-7">
              <div className="text-xs font-semibold text-slate-700 mb-2">Immutable Audit Timeline</div>
              <div className="space-y-2 max-h-64 overflow-y-auto pr-1">
                {traceResult.auditTimeline.map((ev) => (
                  <div key={ev.id} className="flex items-start gap-3 p-2.5 rounded-lg border border-slate-100 bg-white text-xs">
                    <span className="px-2 py-0.5 rounded bg-slate-100 text-slate-700 font-mono text-[10px] font-semibold">
                      {ev.eventType}
                    </span>
                    <div className="flex-1">
                      <div className="text-slate-800 font-medium">{ev.notes}</div>
                      <div className="text-[11px] text-slate-500">
                        {orgName(ev.organizationId)} &middot; Actor: {ev.actor} &middot; Delta:{' '}
                        <span className={ev.quantityDelta >= 0 ? 'text-emerald-700 font-semibold' : 'text-rose-600 font-semibold'}>
                          {ev.quantityDelta >= 0 ? `+${ev.quantityDelta}` : ev.quantityDelta}
                        </span>{' '}
                        (After: {ev.quantityAfter})
                      </div>
                    </div>
                    <span className="text-[10px] text-slate-400 whitespace-nowrap">
                      {new Date(ev.occurredAt).toLocaleTimeString()}
                    </span>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </div>
  );
}
