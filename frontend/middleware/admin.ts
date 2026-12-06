/**
 * SRS 3.2.21.1: the admin panel is for administrators only (others are sent back to the main page),
 * and every session confirms the 6-digit code of the authenticator app first.
 */
export default defineNuxtRouteMiddleware(async (to) => {
  const { isAuthenticated, role } = useAuth();
  if (!isAuthenticated.value) return navigateTo({ path: '/login', query: { redirect: to.fullPath } });
  if (role.value !== 'administrator') {
    useFlash().show(useNuxtApp().$i18n.global.t('admin.no_access'), 'alert');
    return navigateTo('/main');
  }
  if (to.path === '/admin/verify') return;

  const verified = useAdminVerified();
  if (!verified.value) {
    try {
      verified.value = (await useAdmin().twoFactorStatus()).verified;
    } catch {
      verified.value = false;
    }
  }
  if (!verified.value) return navigateTo({ path: '/admin/verify', query: { redirect: to.fullPath } });
});
