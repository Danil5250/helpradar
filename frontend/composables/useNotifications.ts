import type { NotificationItem, NotificationListResponse } from '~/types/notification';

export const useNotifications = () => {
  const unreadCount = useState<number>('notifications.unreadCount', () => 0);
  const items = useState<NotificationItem[]>('notifications.items', () => []);
  const loading = useState<boolean>('notifications.loading', () => false);

  async function refreshCount(): Promise<number> {
    try {
      const result = await apiFetch<{ unreadCount: number }>('/notifications/unread-count');
      unreadCount.value = result.unreadCount;
      return result.unreadCount;
    } catch {
      return unreadCount.value;
    }
  }

  async function fetchPage(page = 1, unreadOnly = false): Promise<NotificationListResponse> {
    loading.value = true;
    try {
      const result = await apiFetch<NotificationListResponse>('/notifications', {
        query: { page, ...(unreadOnly ? { unreadOnly: true } : {}) },
      });
      unreadCount.value = result.unreadCount;
      if (page === 1 && !unreadOnly) items.value = result.items;
      return result;
    } finally {
      loading.value = false;
    }
  }

  async function markRead(id: number): Promise<void> {
    const result = await apiFetch<{ unreadCount: number }>(`/notifications/${id}/read`, { method: 'PATCH' });
    unreadCount.value = result.unreadCount;
    const now = new Date().toISOString();
    items.value = items.value.map((item) => (item.id === id && !item.readAt ? { ...item, readAt: now } : item));
  }

  async function markAllRead(): Promise<void> {
    await apiFetch<{ unreadCount: number }>('/notifications/read-all', { method: 'POST' });
    unreadCount.value = 0;
    const now = new Date().toISOString();
    items.value = items.value.map((item) => (item.readAt ? item : { ...item, readAt: now }));
  }

  function reset(): void {
    unreadCount.value = 0;
    items.value = [];
    loading.value = false;
  }

  function localizedItem(item: NotificationItem, locale: string): { title: string; body: string } {
    return locale === 'en' ? { title: item.titleEn, body: item.bodyEn } : { title: item.titleUk, body: item.bodyUk };
  }

  return { unreadCount, items, loading, refreshCount, fetchPage, markRead, markAllRead, reset, localizedItem };
};
