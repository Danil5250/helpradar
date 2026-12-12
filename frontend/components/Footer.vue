<template>
  <footer class="mt-16 border-t-2 border-sand-dark bg-almost-white font-montserratRegular">
    <div class="px-8 md:px-12 xl:px-28 py-8 flex flex-col md:flex-row justify-between items-start gap-8 text-charcoal">
      <NuxtLink to="/main" :aria-label="t('main')"><HelpRadarLogo /></NuxtLink>
      <div>
        <h3 class="font-bold mb-2">{{ t('navigationUPPER') }}</h3>
        <!-- the same capitals as the header menu -->
        <ul class="flex flex-col gap-2 uppercase text-sm">
          <li>
            <NuxtLink to="/main" class="hover:text-forest hover:underline">{{ t('advertisement') }}</NuxtLink>
          </li>
          <li>
            <NuxtLink to="/gatherings" class="hover:text-forest hover:underline">{{ t('gathering.title') }}</NuxtLink>
          </li>
          <li>
            <NuxtLink to="/how-it-works" class="hover:text-forest hover:underline">{{ t('how.nav') }}</NuxtLink>
          </li>
          <li v-if="isAuthenticated && !isAdmin">
            <NuxtLink to="/my-announcements" class="hover:text-forest hover:underline">{{ t('my_announcements') }}</NuxtLink>
          </li>
          <li v-if="isAuthenticated && !isAdmin">
            <NuxtLink to="/my-help" class="hover:text-forest hover:underline">{{ t('help.my_help') }}</NuxtLink>
          </li>
          <li v-if="isAuthenticated">
            <NuxtLink to="/chat" class="hover:text-forest hover:underline">{{ t('chat.title') }}</NuxtLink>
          </li>
          <li v-if="isAdmin">
            <NuxtLink to="/admin" class="hover:text-forest hover:underline">{{ t('admin.title') }}</NuxtLink>
          </li>
          <li v-if="isAuthenticated && !isAdmin">
            <NuxtLink to="/add-announcement" class="hover:text-forest hover:underline">{{ t('add_announcement') }}</NuxtLink>
          </li>
        </ul>
      </div>
      <div class="max-w-xs">
        <h3 class="font-bold mb-2">{{ t('emergencyUPPER') }}</h3>
        <p>{{ t('call_112') }}</p>
        <a href="tel:112" class="font-bold text-forest hover:underline text-pxl">112</a>
      </div>

      <LanguageSelector />
    </div>
    <div class="px-8 md:px-12 xl:px-28 pb-6 text-xs text-charcoal">©{{ year }} HELPRADAR. {{ t('all_rights_reserved') }}</div>
  </footer>
</template>

<script setup lang="ts">
// Composables
const { isAuthenticated, role } = useAuth();
const isAdmin = computed(() => role.value === 'administrator');

// Utils
const { t } = useI18n();

// Constants
const year = new Date().getFullYear();
</script>
