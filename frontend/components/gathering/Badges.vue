<template>
  <div class="flex flex-wrap justify-end items-center gap-2 w-full">
    <span
      class="inline-flex items-center gap-2 whitespace-nowrap rounded-full px-4 py-1 text-sm font-montserratRegular font-bold text-almost-white"
      :class="gathering.status === 'Active' && gathering.isUrgent ? 'bg-radar !text-charcoal' : 'bg-forest'"
      data-test="gathering-status"
    >
      <AppIcon v-if="gathering.status === 'Closed'" name="check-circle" class="h-4 w-4" />{{
        t(
          gathering.status === 'Hidden'
            ? 'gathering.suspended'
            : gathering.status === 'Closed'
              ? 'gathering.closed'
              : gathering.isUrgent
                ? 'gathering.urgent'
                : 'gathering.active'
        )
      }}
    </span>
    <span
      v-if="gathering.status === 'Closed' && gathering.report"
      class="inline-flex items-center gap-1.5 whitespace-nowrap rounded-full border border-forest px-3 py-1 text-sm font-montserratRegular font-bold text-forest"
      data-test="gathering-report-badge"
    >
      <AppIcon name="file" class="h-4 w-4" />{{ t('gathering.report_added') }}
    </span>
    <span class="bg-sage text-almost-white text-sm px-4 py-1 rounded-l-full font-montserratRegular tracking-wide"
      ><SearchHighlight :text="categoryLabel(gathering.category)" :query="query"
    /></span>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Gathering } from '~/types/gathering';

// Props
defineProps<{ query?: string; gathering: Gathering }>();

// Utils
const { t } = useI18n();
const categoryLabel = useCategoryLabel();
</script>
