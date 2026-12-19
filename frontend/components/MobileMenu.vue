<template>
  <div
    class="lg:hidden fixed top-20 left-0 right-0 bg-almost-white z-20 overflow-hidden transform transition-all duration-500 ease-in-out"
    :class="isOpen ? 'h-[calc(100dvh-5rem)]' : 'h-0'"
    :inert="!isOpen"
  >
    <nav class="h-full flex flex-col overflow-y-auto px-8 md:px-12 pt-4 pb-24 text-lg">
      <NavItem v-for="item in navItems" :key="item.to" :text="item.text" :to="item.to" :badge="item.badge" :nested="item.nested" />
      <NavItem v-if="isAuthenticated" :text="t('notifications.nav')" to="/notifications" :badge="notificationsUnread" />
      <NavItem :text="t('how.nav')" to="/how-it-works" is-last />

      <!-- the account block: who is signed in on the left, language and the account buttons on the right -->
      <div class="pt-6 border-t-2 border-sand flex flex-col md:flex-row md:items-center md:justify-between gap-5">
        <template v-if="isAuthenticated && user">
          <NuxtLink to="/profile" class="font-montserratMedium flex items-center gap-3 hover:text-forest"
            ><img :src="user.avatarUrl" alt="" class="w-10 h-10 rounded-full object-cover" />{{ user.firstName }} {{ user.lastName }}</NuxtLink
          >
          <div class="flex items-center justify-between md:justify-end gap-5">
            <LanguageSelector />
            <AppButton variant="secondary" @click="emit('logout')">{{ t('log_outUPPER') }}</AppButton>
          </div>
        </template>
        <template v-else>
          <LanguageSelector />
          <div class="flex flex-col md:flex-row gap-3">
            <AppButton to="/login" variant="secondary" class="w-full md:w-auto">{{ t('log_inUPPER') }}</AppButton>
            <AppButton to="/registration" class="w-full md:w-auto">{{ t('registrationUPPER') }}</AppButton>
          </div>
        </template>
      </div>
    </nav>
  </div>
</template>

<script setup lang="ts">
// Props
defineProps<{ isOpen: boolean; navItems: { text: string; to: string; badge?: number; nested?: boolean }[] }>();

// Emits
const emit = defineEmits<{ logout: [] }>();

// Composables
const { user, isAuthenticated } = useAuth();
const { unreadCount: notificationsUnread } = useNotifications();

// Utils
const { t } = useI18n();
</script>
