import { distanceMeters } from '../common/utils/geo';
import { WidenPublicAnnouncementLocations1796800000000 } from './1796800000000-WidenPublicAnnouncementLocations';

describe('WidenPublicAnnouncementLocations migration', () => {
  it('moves existing public points 500–700 metres from the exact place', async () => {
    const query = jest
      .fn()
      .mockResolvedValueOnce([{ id: 7, latitude: '50.45', longitude: '30.52' }])
      .mockResolvedValue(undefined);
    await new WidenPublicAnnouncementLocations1796800000000().up({
      query,
    } as never);
    const [sql, parameters] = query.mock.calls[1] as [string, number[]];
    expect(sql).toContain('"approx_latitude"');
    expect(parameters[2]).toBe(7);
    expect(
      distanceMeters(
        { latitude: 50.45, longitude: 30.52 },
        { latitude: parameters[0], longitude: parameters[1] },
      ),
    ).toBeGreaterThanOrEqual(499.8);
    expect(
      distanceMeters(
        { latitude: 50.45, longitude: 30.52 },
        { latitude: parameters[0], longitude: parameters[1] },
      ),
    ).toBeLessThanOrEqual(700.2);
  });
});
