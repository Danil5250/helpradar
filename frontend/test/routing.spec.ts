import { describe, expect, it } from 'vitest';
import { osrmServiceUrl, straightDistanceKm, travelTime } from '../utils/routing';

describe('routes', () => {
  it('measures the straight distance', () => {
    const kharkiv = { lat: 49.9935, lng: 36.2304 };
    expect(straightDistanceKm(kharkiv, kharkiv)).toBe(0);
    expect(straightDistanceKm(kharkiv, { lat: 50.4501, lng: 30.5234 })).toBeCloseTo(409, -1);
  });

  it('splits the travel time into hours and minutes', () => {
    expect(travelTime(10)).toEqual({ h: 0, m: 1 });
    expect(travelTime(372)).toEqual({ h: 0, m: 6 });
    expect(travelTime(2 * 3600 + 5 * 60)).toEqual({ h: 2, m: 5 });
  });

  it('selects the OSRM server of the travel mode', () => {
    expect(osrmServiceUrl('https://osrm.test/routed-{mode}/route/v1', 'bike')).toBe('https://osrm.test/routed-bike/route/v1');
  });
});
