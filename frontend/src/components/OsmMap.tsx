import { useEffect, useRef } from 'react';
import L from 'leaflet';
import type { AvailabilityResult } from '../types';

interface OsmMapProps {
  center: [number, number];
  radiusKm: number;
  results: AvailabilityResult[];
  selectedOrgId?: number | null;
  onSelectOrg?: (orgId: number) => void;
}

const STATUS_COLORS: Record<string, string> = {
  IN_STOCK: '#059669',
  EXPIRING_SURPLUS: '#d97706',
  LOW_STOCK: '#ea580c',
};

export function OsmMap({ center, radiusKm, results, selectedOrgId, onSelectOrg }: OsmMapProps) {
  const containerRef = useRef<HTMLDivElement | null>(null);
  const mapRef = useRef<L.Map | null>(null);
  const layerRef = useRef<L.LayerGroup | null>(null);

  useEffect(() => {
    if (!containerRef.current || mapRef.current) return;

    const map = L.map(containerRef.current).setView(center, 12);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      attribution: '&copy; OpenStreetMap contributors',
      maxZoom: 19,
    }).addTo(map);

    layerRef.current = L.layerGroup().addTo(map);
    mapRef.current = map;

    return () => {
      map.remove();
      mapRef.current = null;
      layerRef.current = null;
    };
  }, []);

  useEffect(() => {
    const map = mapRef.current;
    const layer = layerRef.current;
    if (!map || !layer) return;

    layer.clearLayers();
    map.setView(center, radiusKm > 40 ? 10 : 12);

    L.circle(center, {
      radius: radiusKm * 1000,
      color: '#0d9488',
      fillColor: '#14b8a6',
      fillOpacity: 0.08,
      weight: 1.5,
      dashArray: '5, 5',
    }).addTo(layer);

    L.circleMarker(center, {
      radius: 7,
      color: '#0f172a',
      fillColor: '#38bdf8',
      fillOpacity: 1,
      weight: 2,
    })
      .bindPopup('<strong>Search Origin</strong>')
      .addTo(layer);

    const seenOrgs = new Set<number>();
    for (const item of results) {
      if (seenOrgs.has(item.organizationId)) continue;
      seenOrgs.add(item.organizationId);

      const color = STATUS_COLORS[item.stockStatus] || '#0d9488';
      const isSelected = selectedOrgId === item.organizationId;

      const marker = L.circleMarker([item.latitude, item.longitude], {
        radius: isSelected ? 11 : 8,
        color: isSelected ? '#0f172a' : '#ffffff',
        fillColor: color,
        fillOpacity: 0.92,
        weight: isSelected ? 3 : 2,
      });

      marker.bindPopup(`
        <div style="min-width:210px;font-size:12px;line-height:1.45;">
          <div style="font-weight:700;color:#0f172a;">${item.organizationName}</div>
          <div style="color:#475569;">${item.organizationType} &middot; ${item.distanceKm.toFixed(1)} km</div>
          <div style="margin-top:6px;padding-top:6px;border-top:1px solid #e2e8f0;">
            <div><strong>${item.genericName}</strong> (${item.brandName})</div>
            <div>Available: <strong>${item.totalAvailable}</strong> units &middot; ₹${item.unitPriceInr.toFixed(0)}</div>
            <div>FEFO Expiry: ${item.earliestExpiry} (${item.daysToEarliestExpiry}d)</div>
          </div>
        </div>
      `);

      marker.on('click', () => onSelectOrg?.(item.organizationId));
      marker.addTo(layer);
    }
  }, [center, radiusKm, results, selectedOrgId, onSelectOrg]);

  return (
    <div
      ref={containerRef}
      className="h-[420px] w-full rounded-xl border border-slate-200 shadow-sm overflow-hidden"
    />
  );
}
