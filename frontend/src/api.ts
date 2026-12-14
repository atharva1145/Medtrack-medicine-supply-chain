import type {
  AuthUser,
  AvailabilityResult,
  BatchTraceResponse,
  BulkImportResult,
  DashboardSummary,
  DemandForecastResponse,
  DemoAccountInfo,
  FefoDispenseResponse,
  Medicine,
  MedicineBatch,
  OpenFdaReference,
  Organization,
  RecallResponse,
  RedistributionRecommendation,
  RegionalShortageReport,
  StockAlert,
  StockTransferRequest,
} from './types';

const TOKEN_KEY = 'medtrack_jwt_token';
const USER_KEY = 'medtrack_auth_user';

export function getStoredToken(): string | null {
  return localStorage.getItem(TOKEN_KEY);
}

export function getStoredUser(): AuthUser | null {
  const raw = localStorage.getItem(USER_KEY);
  if (!raw) return null;
  try {
    return JSON.parse(raw) as AuthUser;
  } catch {
    return null;
  }
}

export function setAuthSession(token: string | null, user: AuthUser | null): void {
  if (token && user) {
    localStorage.setItem(TOKEN_KEY, token);
    localStorage.setItem(USER_KEY, JSON.stringify(user));
  } else {
    localStorage.removeItem(TOKEN_KEY);
    localStorage.removeItem(USER_KEY);
  }
}

async function request<T>(url: string, options?: RequestInit): Promise<T> {
  const token = getStoredToken();
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(options?.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers['Authorization'] = `Bearer ${token}`;
  }

  const res = await fetch(url, {
    ...options,
    headers,
  });
  if (!res.ok) {
    const body = await res.json().catch(() => ({}));
    throw new Error(body.message || `Request failed (${res.status})`);
  }
  return res.json();
}

export const api = {
  getDemoAccounts: () => request<DemoAccountInfo[]>('/api/auth/demo-accounts'),
  login: async (email: string, password: string) => {
    const res = await request<{ token: string; user: AuthUser }>('/api/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
    setAuthSession(res.token, res.user);
    return res;
  },
  getSummary: () => request<DashboardSummary>('/api/dashboard/summary'),
  getOrganizations: () => request<Organization[]>('/api/organizations'),
  registerOrganization: (payload: Partial<Organization>) =>
    request<Organization>('/api/organizations', {
      method: 'POST',
      body: JSON.stringify(payload),
    }),
  getMedicines: (query = '') =>
    request<Medicine[]>(`/api/medicines${query ? `?query=${encodeURIComponent(query)}` : ''}`),
  enrichOpenFda: (id: number) =>
    request<Medicine>(`/api/medicines/${id}/enrich-openfda`, { method: 'POST' }),
  lookupOpenFda: (genericName: string) =>
    request<OpenFdaReference>(`/api/medicines/openfda-reference?genericName=${encodeURIComponent(genericName)}`),
  importSampleCatalog: () =>
    request<BulkImportResult>('/api/medicines/import/sample-dataset', { method: 'POST' }),
  importCsvCatalog: (csv: string) =>
    request<BulkImportResult>('/api/medicines/import/csv', {
      method: 'POST',
      body: JSON.stringify({ csv }),
    }),
  searchAvailability: (query: string, lat: number, lng: number, radiusKm: number) =>
    request<AvailabilityResult[]>(
      `/api/availability/search?query=${encodeURIComponent(query)}&lat=${lat}&lng=${lng}&radiusKm=${radiusKm}`
    ),
  getBatches: (organizationId?: number) =>
    request<MedicineBatch[]>(`/api/batches${organizationId ? `?organizationId=${organizationId}` : ''}`),
  receiveBatch: (payload: Record<string, unknown>) =>
    request<MedicineBatch>('/api/batches', { method: 'POST', body: JSON.stringify(payload) }),
  dispenseBatch: (batchId: number, quantity: number, actor: string, notes: string) =>
    request<MedicineBatch>(`/api/batches/${batchId}/dispense`, {
      method: 'POST',
      body: JSON.stringify({ quantity, actor, notes }),
    }),
  dispenseFefo: (organizationId: number, medicineId: number, quantity: number, actor: string, notes = '') =>
    request<FefoDispenseResponse>(`/api/organizations/${organizationId}/dispense`, {
      method: 'POST',
      body: JSON.stringify({ medicineId, quantity, actor, notes }),
    }),
  recallBatch: (batchNumber: string, reason: string, actor = 'QUALITY_RECALL_DESK') =>
    request<RecallResponse>(`/api/batches/recall/${encodeURIComponent(batchNumber)}`, {
      method: 'POST',
      body: JSON.stringify({ reason, actor }),
    }),
  traceBatch: (batchNumber: string) =>
    request<BatchTraceResponse>(`/api/batches/trace/${encodeURIComponent(batchNumber)}`),
  getRecommendations: () => request<RedistributionRecommendation[]>('/api/transfers/recommendations'),
  getTransfers: () => request<StockTransferRequest[]>('/api/transfers'),
  createTransfer: (payload: Record<string, unknown>) =>
    request<StockTransferRequest>('/api/transfers', { method: 'POST', body: JSON.stringify(payload) }),
  approveTransfer: (id: number) => request<StockTransferRequest>(`/api/transfers/${id}/approve`, { method: 'POST' }),
  dispatchTransfer: (id: number) => request<StockTransferRequest>(`/api/transfers/${id}/dispatch`, { method: 'POST' }),
  completeTransfer: (id: number) => request<StockTransferRequest>(`/api/transfers/${id}/complete`, { method: 'POST' }),
  rejectTransfer: (id: number) => request<StockTransferRequest>(`/api/transfers/${id}/reject`, { method: 'POST' }),
  getForecast: (medicineId: number, organizationId?: number) =>
    request<DemandForecastResponse>(
      `/api/forecast/medicine/${medicineId}${organizationId ? `?organizationId=${organizationId}` : ''}`
    ),
  getRegionalShortages: () => request<RegionalShortageReport[]>('/api/forecast/shortages/regional'),
  getAlerts: (unacknowledgedOnly = false) =>
    request<StockAlert[]>(`/api/alerts?unacknowledgedOnly=${unacknowledgedOnly}`),
  acknowledgeAlert: (id: number) => request<StockAlert>(`/api/alerts/${id}/acknowledge`, { method: 'POST' }),
  scanAlerts: () => request<{ newAlertsGenerated: number }>('/api/alerts/scan', { method: 'POST' }),
};
