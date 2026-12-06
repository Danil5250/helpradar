<template>
  <figure class="m-0" :aria-label="title">
    <ul class="flex flex-col gap-2.5">
      <li
        v-for="row in rows"
        :key="row.id"
        class="grid grid-cols-[minmax(0,10rem)_1fr_auto] md:grid-cols-[minmax(0,14rem)_1fr_auto] items-center gap-3 text-sm"
      >
        <span class="truncate" :title="row.label">{{ row.label }}</span>
        <span class="h-3 rounded-r bg-sand/60 overflow-hidden" aria-hidden="true">
          <span class="block h-full rounded-r" :style="{ width: `${(row.total / max) * 100}%`, background: color }" />
        </span>
        <span class="tabular-nums font-montserratMedium">{{ row.total }}</span>
      </li>
    </ul>
    <p v-if="!rows.some((row) => row.total > 0)" class="text-sm text-sage mt-3">{{ t('admin.dashboard.no_data') }}</p>
  </figure>
</template>

<script setup lang="ts">
// Props
const props = defineProps<{ title: string; color: string; rows: Array<{ id: number; label: string; total: number }> }>();

// Utils
const { t } = useI18n();

// Computed
const max = computed(() => Math.max(1, ...props.rows.map((row) => row.total)));
</script>
