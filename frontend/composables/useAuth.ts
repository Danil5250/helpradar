import type { DefaultSearchRadiusKm } from '~/types/announcement';

export type UserRole = 'guest' | 'person_in_need' | 'volunteer' | 'administrator';

export interface AuthUser {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  role: UserRole;
  phoneNumber: string | null;
  city: string | null;
  avatarUrl: string;
  defaultSearchRadiusKm?: DefaultSearchRadiusKm;
}

interface SessionResponse {
  user: AuthUser;
  expiresAt: string;
  message?: string;
}

export const useAuth = () => {
  const user = useState<AuthUser | null>('auth.user', () => null);
  const loaded = useState<boolean>('auth.loaded', () => false);

  const isAuthenticated = computed(() => user.value !== null);
  const role = computed<UserRole | null>(() => user.value?.role ?? null);
  const canPublish = computed(() => role.value === 'person_in_need' || role.value === 'volunteer');

  async function fetchMe(): Promise<void> {
    try {
      // guests receive a successful null response.
      user.value = (await apiFetch<{ user: AuthUser | null }>('/auth/me')).user;
    } catch {
      user.value = null;
    } finally {
      loaded.value = true;
    }
  }

  async function login(email: string, password: string): Promise<SessionResponse> {
    const result = await apiFetch<SessionResponse>('/auth/login', { method: 'POST', body: { email, password } });
    user.value = result.user;
    return result;
  }

  async function verifyEmail(token: string): Promise<SessionResponse> {
    const result = await apiFetch<SessionResponse>('/auth/verify-email', { method: 'POST', body: { token } });
    user.value = result.user;
    return result;
  }

  async function logout(): Promise<void> {
    try {
      await apiFetch('/auth/logout', { method: 'POST' });
    } finally {
      clearFeedSession();
      user.value = null;
      useState<number>('notifications.unreadCount').value = 0;
      useState<unknown[]>('notifications.items').value = [];
      // the second factor of the admin panel belongs to the session that just ended
      useState<boolean>('admin.verified').value = false;
    }
  }

  function clearFeedSession() {
    const prefix = `feed.${user.value?.id ?? 'guest'}.`;
    try {
      for (const key of Object.keys(sessionStorage)) if (key.startsWith(prefix)) sessionStorage.removeItem(key);
    } catch {
      /* Storage may be disabled. */
    }
    useState('map.searchCenter').value = null;
  }

  function sessionEnded(): void {
    clearFeedSession();
    user.value = null;
    useState<number>('notifications.unreadCount').value = 0;
    useState<unknown[]>('notifications.items').value = [];
    useState<boolean>('admin.verified').value = false;
  }

  function forgotPassword(email: string, locale: string): Promise<{ code: string; message: string }> {
    return apiFetch('/auth/forgot-password', { method: 'POST', body: { email, locale } });
  }

  function checkResetToken(token: string): Promise<{ code: string }> {
    return apiFetch('/auth/check-reset-token', { method: 'POST', body: { token } });
  }

  async function resetPassword(token: string, password: string, passwordConfirm: string): Promise<void> {
    await apiFetch('/auth/reset-password', { method: 'POST', body: { token, password, passwordConfirm } });
    user.value = null;
  }

  return { user, loaded, isAuthenticated, role, canPublish, fetchMe, login, verifyEmail, logout, sessionEnded, forgotPassword, checkResetToken, resetPassword };
};
