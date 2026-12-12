import type { RoutePoint } from '~/utils/routing';

export const useSearchCenter = () => useState<RoutePoint | null>('map.searchCenter', () => null);
