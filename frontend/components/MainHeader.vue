<template>
  <header
    class="header w-full fixed bg-almost-white top-0 left-0 z-30 shadow-sm"
    :class="isVisible || isMobileMenuOpen ? 'header-slide-in' : 'header-slide-out'"
  >
    <div class="flex justify-between items-center gap-6 px-8 py-6 md:px-12 2xl:px-20">
      <NuxtLink to="/main" :aria-label="t('main')">
        <HelpRadarLogo />
      </NuxtLink>
      <nav class="flex-grow min-w-0 hidden lg:flex gap-6 2xl:gap-8 items-center" :aria-label="t('navigationUPPER')">
        <NavItem v-for="item in navItems" :key="item.to" :text="item.text" :to="item.to" :badge="item.badge" :nested="item.nested" is-last />
      </nav>
      <div class="hidden lg:flex items-center gap-5 shrink-0">
        <LanguageSelector />
        <NotificationBell v-if="isAuthenticated" />
        <template v-if="isAuthenticated && user">
          <NuxtLink
            to="/profile"
            class="font-montserratMedium flex items-center gap-2 whitespace-nowrap hover:text-forest"
            :aria-label="t('my_profile')"
            :title="`${user.firstName} ${user.lastName}`"
            data-test="user-name"
          >
            <!-- the name needs room: on narrower screens only the avatar is shown -->
            <img :src="user.avatarUrl" alt="" class="w-9 h-9 rounded-full object-cover" /><span class="hidden 2xl:inline"
              >{{ user.firstName }} {{ user.lastName }}</span
            >
          </NuxtLink>
          <AppButton variant="secondary" data-test="logout" @click="logout">{{ t('log_outUPPER') }}</AppButton>
        </template>
        <template v-else>
          <AppButton to="/login" variant="secondary">{{ t('log_inUPPER') }}</AppButton>
          <AppButton to="/registration">{{ t('registrationUPPER') }}</AppButton>
        </template>
      </div>
      <div class="lg:hidden ml-auto flex items-center gap-3 z-30">
        <NuxtLink
          v-if="isAuthenticated"
          to="/notifications"
          class="relative inline-flex h-10 w-10 items-center justify-center rounded-full text-charcoal transition hover:bg-sand/70 hover:text-forest focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/60"
          :aria-label="t('notifications.title')"
          data-test="notifications-bell-mobile"
        >
          <AppIcon name="bell" class="h-6 w-6" />
          <span
            v-if="notificationsUnread > 0"
            class="absolute -top-0.5 -right-0.5 inline-flex min-w-[1.25rem] h-5 items-center justify-center rounded-full bg-radar px-1 text-xs font-bold leading-none text-charcoal"
            data-test="notifications-badge-mobile"
            >{{ notificationsUnread > 99 ? '99+' : notificationsUnread }}</span
          >
        </NuxtLink>
        <button
          type="button"
          class="cursor-pointer text-charcoal"
          :aria-expanded="isMobileMenuOpen"
          aria-controls="mobile-menu"
          :aria-label="isMobileMenuOpen ? t('close') : t('menu')"
          @click="isMobileMenuOpen = !isMobileMenuOpen"
        >
          <AppIcon :name="isMobileMenuOpen ? 'close' : 'menu'" class="h-7 w-7" />
        </button>
      </div>
    </div>

    <MobileMenu id="mobile-menu" :is-open="isMobileMenuOpen" :nav-items="navItems" @logout="logout" />
  </header>
</template>

<script setup lang="ts">
// Composables
const { user, isAuthenticated, role, logout: doLogout } = useAuth();
const adminPending = useAdminBadge();
const { show } = useFlash();
const { unread } = useChat();
const { unreadCount: notificationsUnread } = useNotifications();

// Utils
const { t } = useI18n();
const route = useRoute();

// Data
const isMobileMenuOpen = ref(false);
const isVisible = ref(true);
const lastScrollY = ref(0);

// Computed
const isAdmin = computed(() => role.value === 'administrator');
const navItems = computed<{ text: string; to: string; badge?: number; nested?: boolean }[]>(() => [
  { text: t('advertisementUPPER'), to: '/main' },
  { text: t('gathering.title'), to: '/gatherings', nested: true },
  ...(isAuthenticated.value && !isAdmin.value ? [{ text: t('my_announcementsUPPER'), to: '/my-announcements' }] : []),
  ...(isAuthenticated.value && !isAdmin.value ? [{ text: t('help.my_help'), to: '/my-help' }] : []),
  ...(isAuthenticated.value ? [{ text: t('chat.title'), to: '/chat', badge: unread.value }] : []),
  // SRS 3.2.21: the admin panel is shown to administrators only
  ...(isAdmin.value ? [{ text: t('admin.title'), to: '/admin', badge: adminPending.value, nested: true }] : []),
]);

// Methods
function handleScroll() {
  const current = window.scrollY;
  isVisible.value = current < lastScrollY.value || current === 0;
  lastScrollY.value = current;
}

async function logout() {
  isMobileMenuOpen.value = false;
  await doLogout();
  show(t('logged_out'), 'info');
  await navigateTo('/main');
}

// Watchers
watch(
  () => route.fullPath,
  () => (isMobileMenuOpen.value = false)
);

// Lifecycle
onMounted(() => window.addEventListener('scroll', handleScroll, { passive: true }));
onBeforeUnmount(() => window.removeEventListener('scroll', handleScroll));
</script>
