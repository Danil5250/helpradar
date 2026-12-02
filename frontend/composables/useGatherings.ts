import type { Photo } from '~/types/announcement';
import type { DonationStatus, Gathering, GatheringPage, GatheringPayload, GatheringSort } from '~/types/gathering';

const unwrap = async (request: Promise<{ gathering: Gathering }>): Promise<Gathering> => (await request).gathering;

export const useGatherings = () => ({
  list: (query: { page: number; sort: GatheringSort }): Promise<GatheringPage> => apiFetch('/gatherings', { query }),
  mine: async (): Promise<Gathering[]> => (await apiFetch<{ items: Gathering[] }>('/gatherings/mine')).items,
  get: (id: number | string): Promise<Gathering> => unwrap(apiFetch(`/gatherings/${id}`)),
  checkout: (id: number, amount: number, attemptId: string): Promise<{ url: string }> =>
    apiFetch(`/gatherings/${id}/checkout`, { method: 'POST', body: { amount, attemptId } }),
  receipt: (id: number, sessionId: string): Promise<{ status: DonationStatus }> => apiFetch(`/gatherings/${id}/checkout/${encodeURIComponent(sessionId)}`),
  create: (body: GatheringPayload): Promise<Gathering> => unwrap(apiFetch('/gatherings', { method: 'POST', body })),
  update: (id: number, body: Partial<GatheringPayload>): Promise<Gathering> => unwrap(apiFetch(`/gatherings/${id}`, { method: 'PATCH', body })),
  close: (id: number): Promise<Gathering> => unwrap(apiFetch(`/gatherings/${id}/close`, { method: 'POST' })),
  saveReport: (id: number, text: string): Promise<Gathering> => unwrap(apiFetch(`/gatherings/${id}/report`, { method: 'PUT', body: { text } })),
  remove: (id: number): Promise<{ code: string }> => apiFetch(`/gatherings/${id}`, { method: 'DELETE' }),
  addPhoto: async (id: number, file: File, kind: 'photo' | 'report'): Promise<Photo> => {
    const body = new FormData();
    body.append('photo', file);
    return (await apiFetch<{ photo: Photo }>(`/gatherings/${id}/${kind === 'report' ? 'report/photos' : 'photos'}`, { method: 'POST', body })).photo;
  },
  removePhoto: (id: number, photoId: number): Promise<{ code: string }> => apiFetch(`/gatherings/${id}/photos/${photoId}`, { method: 'DELETE' }),
});
