<template>
  <div>
    <!-- the title stays on one line; when the controls do not fit next to it, they move under it -->
    <div class="flex flex-col md:flex-row md:flex-wrap md:items-center md:justify-between gap-4">
      <div>
        <h1 class="font-kharkiv text-h5 sm:text-h3 xl:text-h2 md:whitespace-nowrap break-words">{{ title }}</h1>
        <p v-if="activeCount !== null" class="text-sm text-sage mt-1" data-test="gathering-count">{{ t('gathering.active_count', { count: activeCount }) }}</p>
      </div>
      <div class="flex flex-col md:flex-row gap-4 items-stretch md:items-center">
        <AppSelect v-model="sort" :options="sortOptions" :prefix="t('sort_by')" data-test="gathering-sort" />
        <AppButton v-if="canPublish" to="/gatherings/create" data-test="gathering-create" class="w-full md:w-auto"
          ><AppIcon name="plus" />{{ t('gathering.create') }}</AppButton
        >
      </div>
    </div>
    <nav v-if="canPublish" class="inline-flex rounded-full border-2 border-forest overflow-hidden mt-6" :aria-label="t('gathering.title')">
      <NuxtLink
        v-for="tab in tabs"
        :key="tab.to"
        :to="tab.to"
        class="px-6 py-2 font-montserratMedium transition"
        :class="route.path === tab.to ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
        >{{ t(tab.label) }}</NuxtLink
      >
    </nav>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { GatheringSort } from '~/types/gathering';

// Props
const sort = defineModel<GatheringSort>({ required: true });
defineProps<{ title: string; activeCount: number | null }>();

// Composables
const { canPublish } = useAuth();

// Utils
const { t } = useI18n();
const route = useRoute();

// Constants
const tabs = [
  { to: '/gatherings', label: 'gathering.all' },
  { to: '/gatherings/mine', label: 'gathering.mine' },
];

// Computed
const sortOptions = computed(() => [
  { value: 'newest' as const, label: t('gathering.sort_newest') },
  { value: 'urgent' as const, label: t('gathering.sort_urgent') },
]);
</script>
