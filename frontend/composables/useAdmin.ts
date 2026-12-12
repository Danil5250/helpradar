import type {
  AdminCategory,
  AdminGathering,
  AdminUser,
  AdminUserCard,
  AuditEntry,
  BlockDuration,
  ComplaintReason,
  Dashboard,
  GatheringStatusFilter,
  ModeratedType,
  ModerationDecision,
  ModerationItem,
  Page,
  QueueItem,
  TwoFactorStatus,
  UserStatusFilter,
} from '~/types/admin';
import type { UserRole } from '~/composables/useAuth';

/** Admin panel API (SRS 3.2.21 - 3.2.23, 3.2.28). Every call except the second factor needs a confirmed code. */
export const useAdmin = () => ({
  twoFactorStatus: (): Promise<TwoFactorStatus> => apiFetch('/admin/2fa'),
  setupTwoFactor: (): Promise<{ secret: string; otpauthUrl: string }> => apiFetch('/admin/2fa/setup', { method: 'POST' }),
  verifyTwoFactor: (code: string): Promise<TwoFactorStatus> => apiFetch('/admin/2fa/verify', { method: 'POST', body: { code } }),

  summary: (): Promise<{ pendingModeration: number }> => apiFetch('/admin/summary'),
  dashboard: (query: { from: string; to: string; region?: string; city?: string }): Promise<Dashboard> => apiFetch('/admin/dashboard', { query }),
  regions: async (): Promise<Array<{ region: string; cities: string[] }>> =>
    (await apiFetch<{ items: Array<{ region: string; cities: string[] }> }>('/admin/dashboard/regions')).items,

  queue: (query: {
    type?: ModeratedType;
    reason?: ComplaintReason;
    from?: string;
    to?: string;
    sort?: 'date' | 'complaints';
    page?: number;
  }): Promise<Page<QueueItem>> => apiFetch('/admin/moderation', { query }),
  openItem: (type: ModeratedType, id: number | string): Promise<ModerationItem> => apiFetch(`/admin/moderation/${type}/${id}`),
  releaseItem: (type: ModeratedType, id: number | string): Promise<void> => apiFetch(`/admin/moderation/${type}/${id}/lock`, { method: 'DELETE' }),
  decide: (type: ModeratedType, id: number | string, decision: ModerationDecision, reason?: string): Promise<ModerationItem> =>
    apiFetch(`/admin/moderation/${type}/${id}/decision`, { method: 'POST', body: { decision, ...(reason ? { reason } : {}) } }),

  gatherings: (query: { q?: string; status?: GatheringStatusFilter; sort?: 'date' | 'complaints'; page?: number }): Promise<Page<AdminGathering>> =>
    apiFetch('/admin/gatherings', { query }),

  users: (query: { q?: string; role?: UserRole; status?: UserStatusFilter; page?: number }): Promise<Page<AdminUser>> => apiFetch('/admin/users', { query }),
  user: (id: number | string): Promise<AdminUserCard> => apiFetch(`/admin/users/${id}`),
  block: (id: number, duration: BlockDuration, reason: string): Promise<AdminUserCard> =>
    apiFetch(`/admin/users/${id}/block`, { method: 'POST', body: { duration, reason } }),
  unblock: (id: number): Promise<AdminUserCard> => apiFetch(`/admin/users/${id}/unblock`, { method: 'POST' }),
  setAdmin: (id: number, admin: boolean): Promise<AdminUserCard> => apiFetch(`/admin/users/${id}/role`, { method: 'POST', body: { admin } }),
  deleteUser: (id: number, reason: string): Promise<AdminUserCard> => apiFetch(`/admin/users/${id}/delete`, { method: 'POST', body: { reason } }),

  categories: async (): Promise<AdminCategory[]> => (await apiFetch<{ items: AdminCategory[] }>('/admin/categories')).items,
  createCategory: async (name: string): Promise<AdminCategory[]> =>
    (await apiFetch<{ items: AdminCategory[] }>('/admin/categories', { method: 'POST', body: { name } })).items,
  renameCategory: async (id: number, name: string): Promise<AdminCategory[]> =>
    (await apiFetch<{ items: AdminCategory[] }>(`/admin/categories/${id}`, { method: 'PATCH', body: { name } })).items,
  deleteCategory: async (id: number): Promise<AdminCategory[]> =>
    (await apiFetch<{ items: AdminCategory[] }>(`/admin/categories/${id}`, { method: 'DELETE' })).items,

  audit: (query: { action?: string; page?: number }): Promise<{ items: AuditEntry[]; page: number; pageSize: number; hasMore: boolean }> =>
    apiFetch('/admin/audit', { query }),
});

/** Counter of the moderation queue in the header menu; refreshed by the admin pages. */
export const useAdminBadge = () => useState<number>('admin.pending', () => 0);

/** The second factor was confirmed in this browser session (mirrors the server side session flag). */
export const useAdminVerified = () => useState<boolean>('admin.verified', () => false);
