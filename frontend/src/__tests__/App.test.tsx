import { describe, it, expect, vi, beforeEach } from 'vitest';
import '@testing-library/jest-dom/vitest';
import { render, screen, waitFor, fireEvent } from '@testing-library/react';
import { App } from '../App';
import { TransfersView } from '../views/TransfersView';
import { setAuthSession } from '../api';

vi.mock('leaflet', () => {
  const chain = {
    setView: () => chain,
    addTo: () => chain,
    clearLayers: () => {},
    bindPopup: () => chain,
    on: () => chain,
    remove: () => {},
  };
  return {
    default: {
      map: () => chain,
      tileLayer: () => chain,
      layerGroup: () => chain,
      circle: () => chain,
      circleMarker: () => chain,
    },
  };
});

describe('MedTrack Frontend', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
    vi.stubGlobal(
      'fetch',
      vi.fn(async (input: RequestInfo | URL) => {
        const url = String(input);
        let data: unknown = [];
        if (url.includes('/api/dashboard/summary')) {
          data = {
            totalOrganizations: 9,
            totalMedicines: 10,
            totalBatches: 21,
            totalAvailableUnits: 2050,
            expiringSoonUnits: 455,
            activeTransfers: 1,
            unacknowledgedAlerts: 6,
            regionalShortageCount: 3,
            platformScopeNotice:
              'MedTrack is a supply chain coordination platform only, not a prescription validation or drug authentication authority.',
          };
        } else if (url.includes('/api/auth/demo-accounts')) {
          data = [
            { id: 1, fullName: 'MedTrack Network Admin', email: 'admin@medtrack.local', role: 'SYSTEM_ADMIN', organizationId: null },
          ];
        } else if (url.includes('/api/transfers/recommendations')) {
          data = [
            {
              sourceOrganizationId: 1,
              sourceOrganizationName: 'Indiranagar Care Pharmacy',
              sourceCity: 'Bengaluru',
              targetOrganizationId: 3,
              targetOrganizationName: 'Koramangala Wellness Chemist',
              targetCity: 'Bengaluru',
              medicineId: 1,
              medicineName: 'Metformin Hydrochloride 500 mg',
              atcCode: 'A10BA02',
              sourceBatchId: 1,
              batchNumber: 'MET-26A1',
              expiryDate: '2027-01-15',
              daysToExpiry: 37,
              sourceAvailableQty: 130,
              targetCurrentQty: 14,
              recommendedTransferQty: 46,
              distanceKm: 5.1,
              urgencyScore: 59.1,
              rationale: 'Batch MET-26A1 expires in 37 days.',
            },
          ];
        } else if (url.includes('/api/transfers') && !url.includes('recommendations')) {
          data = url.endsWith('/api/transfers') ? [] : {};
        }
        return {
          ok: true,
          json: async () => data,
        } as Response;
      })
    );
  });

  it('renders MedTrack header, coordination disclaimer, KPIs, and navigation tabs', async () => {
    render(<App />);
    expect(screen.getByText('MedTrack')).toBeInTheDocument();
    expect(screen.getByText(/Sign In \(JWT Role\)/i)).toBeInTheDocument();

    await waitFor(() => {
      expect(screen.getByText('2,050')).toBeInTheDocument();
    });
    expect(screen.getByText('Expiry Redistribution')).toBeInTheDocument();
    expect(screen.getByText('Forecast & Shortages')).toBeInTheDocument();
  });

  it('attaches JWT Bearer header when submitting an expiry-aware transfer request', async () => {
    setAuthSession('test-jwt-token', {
      userId: 1,
      email: 'admin@medtrack.local',
      fullName: 'MedTrack Network Admin',
      role: 'SYSTEM_ADMIN',
      organizationId: null,
    });

    const onDataChanged = vi.fn();
    render(<TransfersView onDataChanged={onDataChanged} />);

    await waitFor(() => {
      expect(screen.getByText(/Metformin Hydrochloride 500 mg/i)).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Request Transfer/i }));

    await waitFor(() => {
      const calls = vi.mocked(fetch).mock.calls;
      const postCall = calls.find((c) => String(c[0]).endsWith('/api/transfers') && c[1]?.method === 'POST');
      expect(postCall).toBeTruthy();
      expect((postCall![1]!.headers as Record<string, string>)['Authorization']).toBe('Bearer test-jwt-token');
    });
  });
});
