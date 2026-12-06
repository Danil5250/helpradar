<template>
  <AdminShell :title="t('admin.dashboard.title')" :subtitle="periodLabel">
    <!-- filters in one row above the charts (SRS 3.2.28.2) -->
    <div class="flex flex-col xl:flex-row xl:flex-wrap xl:items-center gap-4 mb-6">
      <div class="overflow-x-auto -mx-4 px-4">
        <div class="inline-flex rounded-full border-2 border-forest overflow-hidden whitespace-nowrap" role="group" :aria-label="t('admin.dashboard.period')">
          <button
            v-for="option in RANGES"
            :key="option"
            type="button"
            class="px-4 py-2 text-sm font-montserratMedium transition"
            :class="range === option ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
            :aria-pressed="range === option"
            :data-test="`range-${option}`"
            @click="range = option"
          >
            {{ t(`admin.dashboard.range.${option}`) }}
          </button>
        </div>
      </div>
      <div v-if="range === 'custom'" class="flex flex-wrap items-center gap-2 [&>input]:min-w-0 [&>input]:flex-1">
        <label class="sr-only" for="dash-from">{{ t('admin.dashboard.from') }}</label>
        <input id="dash-from" v-model="customFrom" type="date" :max="customTo" class="h-11 border-2 border-sage rounded-full px-4 bg-almost-white" />
        <span aria-hidden="true">–</span>
        <label class="sr-only" for="dash-to">{{ t('admin.dashboard.to') }}</label>
        <input id="dash-to" v-model="customTo" type="date" :min="customFrom" :max="today" class="h-11 border-2 border-sage rounded-full px-4 bg-almost-white" />
      </div>
      <div class="flex flex-col sm:flex-row gap-3 xl:ml-auto">
        <AppSelect v-model="region" :options="regionOptions" :prefix="t('admin.dashboard.region')" data-test="dash-region" />
        <AppSelect v-if="region" v-model="city" :options="cityOptions" :prefix="t('admin.dashboard.city')" data-test="dash-city" />
      </div>
    </div>

    <p v-if="problem" class="mb-6 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && !data" />

    <template v-if="data">
      <div class="grid grid-cols-2 md:grid-cols-3 xl:grid-cols-4 gap-4" :class="{ 'opacity-60': loading }" aria-live="polite">
        <AdminStatTile
          icon="alert"
          :label="t('admin.kpi.active_requests')"
          :value="number(data.kpi.activeRequests)"
          :hint="t('admin.kpi.now')"
          data-test="kpi-active"
        />
        <AdminStatTile icon="plus" :label="t('admin.kpi.new_requests')" :value="number(data.kpi.newRequests)" :hint="t('admin.kpi.in_period')" />
        <AdminStatTile
          icon="users"
          :label="t('admin.kpi.volunteers')"
          :value="number(data.kpi.volunteersTotal)"
          :hint="t('admin.kpi.verified', { count: number(data.kpi.volunteersVerified) })"
        />
        <AdminStatTile icon="check-circle" :label="t('admin.kpi.completed')" :value="number(data.kpi.completedCases)" :hint="t('admin.kpi.in_period')" />
        <AdminStatTile icon="wallet" :label="t('admin.kpi.funds')" :value="`${number(data.kpi.fundsRaised)} ₴`" :hint="t('admin.kpi.funds_hint')" />
        <AdminStatTile icon="clock" :label="t('admin.kpi.response')" :value="hours(data.kpi.avgResponseHours)" :hint="t('admin.kpi.response_hint')" />
        <NuxtLink to="/admin/moderation" class="contents">
          <AdminStatTile
            icon="flag"
            :label="t('admin.kpi.moderation')"
            :value="number(data.pendingModeration)"
            :hint="t('admin.kpi.moderation_hint')"
            :accent="data.pendingModeration > 0"
          />
        </NuxtLink>
      </div>

      <div class="grid grid-cols-1 xl:grid-cols-5 gap-4 mt-4">
        <section class="bg-almost-white rounded-3xl p-5 md:p-6 xl:col-span-3 min-w-0">
          <h2 class="font-montserratMedium text-lg mb-4">{{ t('admin.dashboard.trend') }}</h2>
          <AdminBarChart
            :title="t('admin.dashboard.trend')"
            :buckets="data.trend.map((row) => row.bucket)"
            :granularity="data.period.bucket"
            :series="[
              { key: 'requests', label: t('admin.dashboard.series_requests'), color: CHART.requests, values: data.trend.map((row) => row.requests) },
              { key: 'completed', label: t('admin.dashboard.series_completed'), color: CHART.completed, values: data.trend.map((row) => row.completed) },
            ]"
          />
        </section>
        <section class="bg-almost-white rounded-3xl p-5 md:p-6 xl:col-span-2 min-w-0">
          <h2 class="font-montserratMedium text-lg mb-4">{{ t('admin.dashboard.by_category') }}</h2>
          <AdminCategoryChart
            :title="t('admin.dashboard.by_category')"
            :color="CHART.completed"
            :rows="data.categories.map((row) => ({ id: row.id, label: categoryLabel(row), total: row.total }))"
          />
        </section>
        <section class="bg-almost-white rounded-3xl p-5 md:p-6 xl:col-span-5 min-w-0">
          <h2 class="font-montserratMedium text-lg mb-1">{{ t('admin.dashboard.response_trend') }}</h2>
          <p class="text-sm text-sage mb-4">{{ t('admin.dashboard.response_trend_hint') }}</p>
          <AdminBarChart
            :title="t('admin.dashboard.response_trend')"
            :buckets="data.trend.map((row) => row.bucket)"
            :granularity="data.period.bucket"
            :height="160"
            :format="(value) => hours(value)"
            :series="[{ key: 'hours', label: t('admin.kpi.response'), color: CHART.completed, values: data.trend.map((row) => row.responseHours) }]"
          />
        </section>
      </div>
    </template>
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { Dashboard } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const badge = useAdminBadge();
const categoryLabel = useCategoryLabel();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.dashboard.title')} - HelpRadar`) });

// Constants
type Range = 'today' | 'week' | 'month' | 'year' | 'custom';
const RANGES: Range[] = ['today', 'week', 'month', 'year', 'custom'];
/** validated pair (orange = requests, green = completed): distinct for colour-blind readers too */
const CHART = { requests: '#E07800', completed: '#4F7A1F' };
const iso = (date: Date) => `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`;
const today = iso(new Date());
const daysAgo = (days: number) => iso(new Date(Date.now() - days * 86_400_000));

// Data
const range = ref<Range>('month');
const customFrom = ref(daysAgo(29));
const customTo = ref(today);
const region = ref('');
const city = ref('');
const regions = ref<Array<{ region: string; cities: string[] }>>([]);
const data = ref<Dashboard | null>(null);
const loading = ref(false);
const problem = ref('');

// Computed
const period = computed(() => {
  if (range.value === 'today') return { from: today, to: today };
  if (range.value === 'week') return { from: daysAgo(6), to: today };
  if (range.value === 'month') return { from: daysAgo(29), to: today };
  if (range.value === 'year') return { from: `${today.slice(0, 4)}-01-01`, to: today };
  return { from: customFrom.value, to: customTo.value };
});
const periodLabel = computed(() => {
  const format = (value: string) => new Date(`${value}T00:00:00`).toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA');
  return `${format(period.value.from)} – ${format(period.value.to)}`;
});
const regionOptions = computed(() => [
  { value: '', label: t('admin.dashboard.all_regions') },
  ...regions.value.map((item) => ({ value: item.region, label: item.region })),
]);
const cityOptions = computed(() => [
  { value: '', label: t('admin.dashboard.all_cities') },
  ...(regions.value.find((item) => item.region === region.value)?.cities ?? []).map((name) => ({ value: name, label: name })),
]);

// Methods
const number = (value: number) => new Intl.NumberFormat(locale.value === 'en' ? 'en-GB' : 'uk-UA').format(value);
function hours(value: number | null) {
  if (value === null) return '—';
  if (value < 1) return t('admin.kpi.minutes', { count: Math.max(1, Math.round(value * 60)) });
  return t('admin.kpi.hours', { count: number(Math.round(value * 10) / 10) });
}

async function load() {
  if (!period.value.from || !period.value.to || period.value.from > period.value.to) {
    problem.value = t('errors.PERIOD_INVALID');
    return;
  }
  loading.value = true;
  problem.value = '';
  try {
    data.value = await admin.dashboard({ ...period.value, ...(region.value ? { region: region.value } : {}), ...(city.value ? { city: city.value } : {}) });
    badge.value = data.value.pendingModeration;
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

// Watchers
watch(region, () => (city.value = ''));
watch([period, region, city], load, { deep: true });

// Lifecycle
onMounted(async () => {
  await load();
  try {
    regions.value = await admin.regions();
  } catch {
    // the location filter just stays on "All regions"
  }
});
</script>
