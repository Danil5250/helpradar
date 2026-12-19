<template>
  <div class="max-w-screen-xl mx-auto pb-8">
    <div class="flex flex-col md:flex-row md:flex-wrap md:items-end md:justify-between gap-4 mt-[2vh]">
      <div class="min-w-0">
        <NuxtLink
          v-if="backTo"
          :to="backTo"
          class="group inline-flex items-center gap-2.5 mb-3 rounded-full pr-2 text-sm font-montserratMedium text-forest transition hover:text-forest-dark focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/60"
          data-test="admin-back"
        >
          <span
            class="inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-full border-2 border-forest bg-almost-white text-forest transition group-hover:bg-forest group-hover:text-almost-white group-hover:ring-2 group-hover:ring-olive/40"
            aria-hidden="true"
          >
            <AppIcon name="arrow-left" class="h-4 w-4 transition-transform group-hover:-translate-x-0.5" />
          </span>
          <span>{{ backLabel || t('back') }}</span>
        </NuxtLink>
        <p class="text-xs uppercase tracking-widest text-sage mb-1 flex items-center gap-2"><AppIcon name="shield" class="h-4 w-4" />{{ t('admin.title') }}</p>
        <h1 class="font-kharkiv text-h4 md:text-h3 xl:text-h2 break-words">{{ title }}</h1>
        <p v-if="subtitle" class="text-sm text-sage mt-1">{{ subtitle }}</p>
      </div>
      <slot name="actions" />
    </div>
    <!-- the same pill tabs as "All gatherings / My gatherings"; they scroll sideways on narrow screens -->
    <nav class="mt-6 overflow-x-auto -mx-4 px-4 pb-1" :aria-label="t('admin.title')">
      <div class="inline-flex rounded-full border-2 border-forest overflow-hidden whitespace-nowrap">
        <NuxtLink
          v-for="tab in tabs"
          :key="tab.to"
          :to="tab.to"
          class="px-5 py-2 font-montserratMedium transition inline-flex items-center gap-2"
          :class="isActive(tab.to) ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
          :aria-current="isActive(tab.to) ? 'page' : undefined"
          >{{ t(tab.label)
          }}<span
            v-if="tab.to === '/admin/moderation' && pending > 0"
            class="min-w-[1.25rem] rounded-full bg-radar px-1.5 text-center text-xs font-bold text-charcoal"
            data-test="admin-pending"
            >{{ pending }}</span
          ></NuxtLink
        >
      </div>
    </nav>
    <div class="mt-6">
      <slot />
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { RouteLocationRaw } from 'vue-router';

// Props
defineProps<{ title: string; subtitle?: string; backTo?: RouteLocationRaw; backLabel?: string }>();

// Utils
const { t } = useI18n();
const route = useRoute();
const pending = useAdminBadge();

// Constants
const tabs = [
  { to: '/admin', label: 'admin.tabs.dashboard' },
  { to: '/admin/moderation', label: 'admin.tabs.moderation' },
  { to: '/admin/gatherings', label: 'admin.tabs.gatherings' },
  { to: '/admin/users', label: 'admin.tabs.users' },
  { to: '/admin/categories', label: 'admin.tabs.categories' },
  { to: '/admin/audit', label: 'admin.tabs.audit' },
];

// Methods
function isActive(path: string) {
  return path === '/admin' ? route.path === '/admin' : route.path === path || route.path.startsWith(`${path}/`);
}

// Lifecycle
onMounted(async () => {
  try {
    pending.value = (await useAdmin().summary()).pendingModeration;
  } catch {
    // the counter is a hint only
  }
});
</script>
