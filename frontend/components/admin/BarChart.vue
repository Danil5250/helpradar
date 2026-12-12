<template>
  <figure class="m-0" :aria-label="title">
    <!-- legend for two or more series: the identity never depends on colour alone -->
    <ul v-if="series.length > 1" class="flex flex-wrap gap-4 text-sm mb-3" aria-hidden="true">
      <li v-for="item in series" :key="item.key" class="flex items-center gap-2">
        <span class="h-3 w-3 rounded-sm" :style="{ background: item.color }" />{{ item.label }}
      </li>
    </ul>
    <div class="relative pl-10">
      <!-- recessive grid: the top value and the baseline -->
      <div aria-hidden="true" class="absolute left-0 top-0 text-xs text-sage">{{ formatValue(max) }}</div>
      <div aria-hidden="true" class="absolute left-0 bottom-6 text-xs text-sage">0</div>
      <div class="absolute left-10 right-0 top-2 border-t border-dashed border-sand" />
      <div class="flex items-end gap-1 border-b border-sand-dark" :style="{ height: `${height}px` }">
        <div
          v-for="(bucket, index) in buckets"
          :key="bucket"
          role="img"
          :aria-label="bucketLabel(bucket, index)"
          tabindex="0"
          class="group relative flex-1 h-full flex items-end justify-center gap-[2px] min-w-0 outline-none focus-visible:ring-2 focus-visible:ring-forest rounded-t"
          @mouseenter="active = index"
          @mouseleave="active = null"
          @focus="active = index"
          @blur="active = null"
        >
          <div
            v-for="item in series"
            :key="item.key"
            class="flex-1 max-w-6 rounded-t transition-opacity"
            :class="active !== null && active !== index ? 'opacity-50' : ''"
            :style="{ height: barHeight(item.values[index]), background: item.color }"
          />
          <!-- hover tooltip: the bucket and every value of it -->
          <div
            v-if="active === index"
            class="absolute bottom-full mb-2 z-10 whitespace-nowrap rounded-lg bg-charcoal text-almost-white text-xs px-3 py-2 shadow-lg pointer-events-none"
            :class="index > buckets.length / 2 ? 'right-0' : 'left-0'"
          >
            <p class="font-bold mb-1">{{ labelOf(bucket) }}</p>
            <p v-for="item in series" :key="item.key" class="flex items-center gap-2">
              <span class="h-2 w-2 rounded-sm" :style="{ background: item.color }" />{{ item.label }}:
              {{ item.values[index] === null ? '—' : formatValue(item.values[index] as number) }}
            </p>
          </div>
        </div>
      </div>
      <div aria-hidden="true" class="flex gap-1 h-6 text-[11px] text-sage">
        <span v-for="(bucket, index) in buckets" :key="bucket" class="flex-1 min-w-0 text-center whitespace-nowrap overflow-visible pt-1">{{
          index % labelEvery === 0 ? shortLabel(bucket) : ''
        }}</span>
      </div>
    </div>
    <!-- the same numbers as a table for screen readers -->
    <!-- a table is wider than 1px whatever its class says, so the hiding wrapper is a div -->
    <div class="sr-only">
      <table>
        <caption>
          {{
            title
          }}
        </caption>
        <thead>
          <tr>
            <th scope="col">{{ t('admin.dashboard.period_column') }}</th>
            <th v-for="item in series" :key="item.key" scope="col">{{ item.label }}</th>
          </tr>
        </thead>
        <tbody>
          <tr v-for="(bucket, index) in buckets" :key="bucket">
            <th scope="row">{{ labelOf(bucket) }}</th>
            <td v-for="item in series" :key="item.key">{{ item.values[index] === null ? '—' : formatValue(item.values[index] as number) }}</td>
          </tr>
        </tbody>
      </table>
    </div>
    <p v-if="empty" class="text-sm text-sage mt-3">{{ emptyText || t('admin.dashboard.no_data') }}</p>
  </figure>
</template>

<script setup lang="ts">
// Props
const props = withDefaults(
  defineProps<{
    title: string;
    buckets: string[];
    /** month buckets are labelled "Dec 2026", day buckets "06.12" */
    granularity: 'day' | 'month';
    series: Array<{ key: string; label: string; color: string; values: Array<number | null> }>;
    height?: number;
    format?: (value: number) => string;
    emptyText?: string;
  }>(),
  { height: 200, format: undefined, emptyText: '' }
);

// Utils
const { t, locale } = useI18n();

// Data
const active = ref<number | null>(null);

// Computed
const max = computed(() => Math.max(1, ...props.series.flatMap((item) => item.values.map((value) => value ?? 0))));
const empty = computed(() => props.series.every((item) => item.values.every((value) => !value)));
/** at most about 10 labels under the axis, so they never collide */
const labelEvery = computed(() => Math.max(1, Math.ceil(props.buckets.length / 10)));

// Methods
function formatValue(value: number) {
  return props.format ? props.format(value) : new Intl.NumberFormat(locale.value === 'en' ? 'en-GB' : 'uk-UA').format(value);
}
function bucketLabel(bucket: string, index: number) {
  const values = props.series.map(({ label, values }) => `${label}: ${values[index] === null ? '—' : formatValue(values[index])}`);
  return [labelOf(bucket), ...values].join(', ');
}
function barHeight(value: number | null) {
  if (!value) return '0';
  // a non-zero value is never thinner than 2px, so it does not vanish
  return `max(2px, ${(value / max.value) * 100}%)`;
}
function shortLabel(bucket: string) {
  const date = new Date(`${bucket}T00:00:00`);
  return props.granularity === 'month'
    ? date.toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { month: 'short' })
    : date.toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { day: '2-digit', month: '2-digit' });
}
function labelOf(bucket: string) {
  const date = new Date(`${bucket}T00:00:00`);
  return props.granularity === 'month'
    ? date.toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { month: 'long', year: 'numeric' })
    : date.toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { day: 'numeric', month: 'long', year: 'numeric' });
}
</script>
