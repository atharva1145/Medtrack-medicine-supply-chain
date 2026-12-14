export interface DashboardSummary {
  totalOrganizations: number;
  totalMedicines: number;
  totalBatches: number;
  totalAvailableUnits: number;
  expiringSoonUnits: number;
  activeTransfers: number;
  unacknowledgedAlerts: number;
  regionalShortageCount: number;
  platformScopeNotice: string;
}

export interface Organization {
  id: number;
  name: string;
  registrationNumber: string;
  type: 'PHARMACY' | 'HOSPITAL' | 'DISTRIBUTOR';
  address: string;
  city: string;
  state: string;
  postalCode?: string;
  latitude: number;
  longitude: number;
  phone?: string;
  email?: string;
  operatingHours?: string;
  verified: boolean;
}

export interface Medicine {
  id: number;
  genericName: string;
  brandName: string;
  atcCode: string;
  atcClass?: string;
  dosageForm: string;
  strength: string;
  manufacturer?: string;
  cdscoCode?: string;
  cdscoSchedule?: string;
  essentialMedicine: boolean;
  ndcCode?: string;
  openFdaReferenceSummary?: string;
  storageCondition?: string;
  referenceSource: string;
}

export interface OpenFdaReference {
  genericName: string;
  productNdc: string;
  route: string;
  indicationsSummary: string;
  sourceStatus: string;
  disclaimer: string;
}

export interface AvailabilityResult {
  organizationId: number;
  organizationName: string;
  organizationType: string;
  address: string;
  city: string;
  latitude: number;
  longitude: number;
  operatingHours: string;
  phone: string;
  distanceKm: number;
  medicineId: number;
  genericName: string;
  brandName: string;
  atcCode: string;
  dosageForm: string;
  strength: string;
  cdscoSchedule: string;
  totalAvailable: number;
  earliestExpiry: string;
  daysToEarliestExpiry: number;
  unitPriceInr: number;
  stockStatus: 'IN_STOCK' | 'LOW_STOCK' | 'EXPIRING_SURPLUS';
  batchCount: number;
}

export interface MedicineBatch {
  id: number;
  organizationId: number;
  medicineId: number;
  batchNumber: string;
  lotCode?: string;
  manufacturer?: string;
  manufacturedDate: string;
  expiryDate: string;
  quantityInitial: number;
  quantityAvailable: number;
  quantityReserved: number;
  reorderThreshold: number;
  unitPriceInr: number;
  status: 'ACTIVE' | 'EXPIRING_SOON' | 'EXPIRED' | 'DEPLETED' | 'QUARANTINED';
  originDistributorId?: number;
  parentBatchId?: number;
}

export interface BatchAuditEvent {
  id: number;
  batchId: number;
  batchNumber: string;
  organizationId: number;
  medicineId: number;
  eventType: string;
  quantityDelta: number;
  quantityAfter: number;
  actor: string;
  referenceId?: string;
  notes?: string;
  occurredAt: string;
}

export interface BatchTraceResponse {
  batchNumber: string;
  medicineName: string;
  batches: Array<{
    batch: MedicineBatch;
    organizationName: string;
    organizationCity: string;
  }>;
  auditTimeline: BatchAuditEvent[];
}

export interface RedistributionRecommendation {
  sourceOrganizationId: number;
  sourceOrganizationName: string;
  sourceCity: string;
  targetOrganizationId: number;
  targetOrganizationName: string;
  targetCity: string;
  medicineId: number;
  medicineName: string;
  atcCode: string;
  sourceBatchId: number;
  batchNumber: string;
  expiryDate: string;
  daysToExpiry: number;
  sourceAvailableQty: number;
  targetCurrentQty: number;
  recommendedTransferQty: number;
  distanceKm: number;
  urgencyScore: number;
  rationale: string;
}

export interface StockTransferRequest {
  id: number;
  sourceOrganizationId: number;
  targetOrganizationId: number;
  medicineId: number;
  sourceBatchId: number;
  batchNumber: string;
  quantityRequested: number;
  quantityApproved?: number;
  priority: 'EXPIRY_REDISTRIBUTION' | 'SHORTAGE_EMERGENCY' | 'ROUTINE';
  status: 'REQUESTED' | 'APPROVED' | 'IN_TRANSIT' | 'COMPLETED' | 'REJECTED' | 'CANCELLED';
  reason?: string;
  requestedBy?: string;
  approvedBy?: string;
  resultingBatchId?: number;
  createdAt: string;
  completedAt?: string;
}

export interface DemandForecastResponse {
  organizationId: number | null;
  organizationName: string;
  medicineId: number;
  medicineName: string;
  atcCode: string;
  currentStock: number;
  avgDailyDemand: number;
  trendSlopePerDay: number;
  forecast7Day: number;
  forecast14Day: number;
  forecast30Day: number;
  daysOfSupplyRemaining: number;
  predictedStockoutDate: string;
  recommendedReorderQty: number;
  riskLevel: 'LOW' | 'MODERATE' | 'HIGH' | 'CRITICAL';
  historicalSeries: Array<{ date: string; units: number }>;
  forecastSeries: Array<{ date: string; units: number }>;
}

export interface RegionalShortageReport {
  city: string;
  medicineId: number;
  medicineName: string;
  atcCode: string;
  totalFacilities: number;
  facilitiesLowOrOut: number;
  totalCityStock: number;
  totalDailyDemand: number;
  regionalDaysOfSupply: number;
  severity: 'NORMAL' | 'WATCH' | 'SHORTAGE_ALERT' | 'CRITICAL_SHORTAGE';
  recommendation: string;
}

export interface StockAlert {
  id: number;
  organizationId?: number;
  medicineId?: number;
  batchId?: number;
  regionCity?: string;
  alertType: string;
  severity: 'INFO' | 'WARNING' | 'CRITICAL';
  message: string;
  acknowledged: boolean;
  createdAt: string;
}

export interface AuthUser {
  userId: number;
  email: string;
  fullName: string;
  role: 'PATIENT' | 'PHARMACY_ADMIN' | 'HOSPITAL_ADMIN' | 'DISTRIBUTOR' | 'SYSTEM_ADMIN';
  organizationId?: number | null;
}

export interface DemoAccountInfo {
  id: number;
  fullName: string;
  email: string;
  role: AuthUser['role'];
  organizationId?: number | null;
}

export interface FefoDispenseResponse {
  organizationId: number;
  medicineId: number;
  requestedQuantity: number;
  totalDispensed: number;
  allocations: Array<{
    batchId: number;
    batchNumber: string;
    expiryDate: string;
    quantityDispensed: number;
    remainingInBatch: number;
  }>;
}

export interface RecallResponse {
  batchNumber: string;
  batchesQuarantined: number;
  totalUnitsQuarantined: number;
  quarantinedBatchIds: number[];
  affectedOrganizationIds: number[];
  reason: string;
}

export interface BulkImportResult {
  importedCount: number;
  skippedCount: number;
  importedMedicines: Medicine[];
}

