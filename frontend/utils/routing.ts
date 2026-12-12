import type { Map as LeafletMap } from 'leaflet';

export type TravelMode = 'car' | 'bike' | 'foot';
export type RoutePoint = { lat: number; lng: number };

export interface BuiltRoute {
  distanceMeters: number;
  seconds: number;
  steps: { text: string; meters: number }[];
  /** Takes the line off the map. */
  remove: () => void;
}

/** Straight-line (great-circle) distance in km. */
export function straightDistanceKm(from: RoutePoint, to: RoutePoint): number {
  const rad = (degrees: number) => (degrees * Math.PI) / 180;
  const a = Math.sin(rad(to.lat - from.lat) / 2) ** 2 + Math.cos(rad(from.lat)) * Math.cos(rad(to.lat)) * Math.sin(rad(to.lng - from.lng) / 2) ** 2;
  return 6371 * 2 * Math.asin(Math.min(1, Math.sqrt(a)));
}

/** Hours and minutes of the trip; a trip is never shown as "0 min". */
export function travelTime(seconds: number): { h: number; m: number } {
  const total = Math.max(1, Math.round(seconds / 60));
  return { h: Math.floor(total / 60), m: total % 60 };
}

export const osrmServiceUrl = (template: string, mode: TravelMode): string => template.replace('{mode}', mode);

/** Public transport is delegated to Google Maps because the configured OSRM servers have no transit network. */
export function transitDirectionsUrl(to: RoutePoint, from?: RoutePoint | null): string {
  const query = new URLSearchParams({ api: '1', destination: `${to.lat},${to.lng}`, travelmode: 'transit' });
  if (from) query.set('origin', `${from.lat},${from.lng}`);
  return `https://www.google.com/maps/dir/?${query}`;
}

/** Leaflet Routing Machine is a browser script: it extends the global Leaflet object. */
async function loadRoutingMachine(): Promise<any> {
  const imported: any = await import('leaflet');
  const L = imported.default ?? imported;
  (window as any).L = L;
  await import('leaflet-routing-machine');
  return L;
}

export async function buildRoute(options: {
  map: () => LeafletMap | null;
  from: RoutePoint;
  to: RoutePoint;
  mode: TravelMode;
  locale: string;
  urlTemplate: string;
  signal: AbortSignal;
}): Promise<BuiltRoute> {
  const L = await loadRoutingMachine();
  options.signal.throwIfAborted();
  const router = L.Routing.osrmv1({
    serviceUrl: osrmServiceUrl(options.urlTemplate, options.mode),
    profile: 'driving',
    language: options.locale,
    timeout: 15_000,
    suppressDemoServerWarning: true,
  });
  const waypoints = [options.from, options.to].map((point) => L.Routing.waypoint(L.latLng(point.lat, point.lng)));
  const route = await new Promise<any>((resolve, reject) => {
    const request = router.route(waypoints, (error: unknown, routes?: any[]) =>
      error || !routes?.length ? reject(new Error('Route unavailable')) : resolve(routes[0])
    );
    options.signal.addEventListener('abort', () => {
      request?.abort?.();
      reject(options.signal.reason);
    });
  });
  options.signal.throwIfAborted();
  const map = options.map();
  if (!map) throw new Error('The map is closed');
  const line = L.Routing.line(route, {
    styles: [
      { color: '#FFFFFF', opacity: 0.9, weight: 9 },
      { color: '#FF8C00', opacity: 1, weight: 5 },
    ],
    addWaypoints: false,
    extendToWaypoints: true,
    missingRouteTolerance: 10,
    missingRouteStyles: [{ color: '#5B7065', opacity: 0.8, weight: 4, dashArray: '6,10' }],
  }).addTo(map);
  map.fitBounds(L.latLngBounds([...route.coordinates, options.from, options.to]).pad(0.1));
  return {
    distanceMeters: route.summary.totalDistance,
    seconds: route.summary.totalTime,
    steps: route.instructions.map((step: { text: string; distance: number }) => ({ text: step.text, meters: step.distance })),
    remove: () => line.remove(),
  };
}
