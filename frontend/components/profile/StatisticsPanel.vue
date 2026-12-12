<template>
  <div class="flex flex-col gap-6" data-test="profile-statistics">
    <!-- header and period switcher (SRS 3.2.13.2) -->
    <div class="bg-almost-white rounded-3xl p-6 flex flex-col sm:flex-row sm:flex-wrap sm:items-center justify-between gap-4">
      <div>
        <h2 class="font-kharkiv text-h5 xl:text-h4">{{ t('stats.title') }}</h2>
        <p class="text-sm text-sage mt-1">{{ t('stats.subtitle') }}</p>
      </div>
      <div class="overflow-x-auto -mx-2 px-2">
        <div class="inline-flex rounded-full border-2 border-forest overflow-hidden whitespace-nowrap" role="group" :aria-label="t('stats.period_label')">
          <button
            v-for="option in STATISTICS_PERIODS"
            :key="option"
            type="button"
            class="px-4 py-2 text-sm font-montserratMedium transition"
            :class="period === option ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
            :aria-pressed="period === option"
            :data-test="`stats-period-${option}`"
            @click="period = option"
          >
            {{ t(`stats.period.${option}`) }}
          </button>
        </div>
      </div>
    </div>

    <LoadingSpinner v-if="loading" />

    <div v-else-if="loadError" class="bg-almost-white rounded-3xl p-8 text-center" role="alert" data-test="stats-error">
      <p class="inline-block mb-4 border-l-4 border-radar bg-sand/50 rounded-r-lg px-4 py-2">{{ loadError }}</p>
      <div>
        <AppButton variant="secondary" @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>

    <template v-else-if="stats">
      <!-- SRS 3.2.13.5: no activity yet -->
      <div v-if="!stats.hasAnyActivity" class="bg-almost-white rounded-3xl p-8 text-center" data-test="stats-empty">
        <span class="grid place-items-center w-14 h-14 rounded-full bg-sand mx-auto mb-4">
          <AppIcon name="chart" class="w-7 h-7 text-forest" />
        </span>
        <h3 class="font-kharkiv text-h5 mb-2">{{ t('stats.empty') }}</h3>
        <p class="text-sm text-sage mb-6 max-w-md mx-auto">
          {{ t(stats.role === 'volunteer' ? 'stats.empty_volunteer_hint' : 'stats.empty_requester_hint') }}
        </p>
        <AppButton :to="stats.role === 'volunteer' ? '/main' : '/add-announcement'">
          {{ t(stats.role === 'volunteer' ? 'back_to_list' : 'create_request') }}
        </AppButton>
      </div>

      <template v-else>
        <p
          v-if="!stats.hasPeriodActivity"
          class="border-l-4 border-sage bg-almost-white rounded-r-xl px-4 py-3 text-sm text-sage"
          role="status"
          data-test="stats-period-empty"
        >
          {{ t('stats.period_empty') }}
        </p>

        <!-- SRS 3.2.13.4: statistic tiles with the main numbers -->
        <div v-if="stats.volunteer" class="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4" aria-live="polite" data-test="stats-tiles-volunteer">
          <AdminStatTile
            icon="check-circle"
            :label="t('stats.tile.help_provided')"
            :value="num(stats.volunteer.helpCompleted)"
            :hint="periodHint"
            data-test="stat-help-completed"
          />
          <AdminStatTile
            icon="send"
            :label="t('stats.tile.responses_sent')"
            :value="num(stats.volunteer.responsesSent)"
            :hint="stats.volunteer.offersCreated > 0 ? t('stats.hint.offers_created', { count: num(stats.volunteer.offersCreated) }) : periodHint"
            data-test="stat-responses-sent"
          />
          <AdminStatTile
            icon="chat"
            :label="t('stats.tile.reviews_received')"
            :value="num(stats.volunteer.reviewsReceived)"
            :hint="periodHint"
            data-test="stat-reviews-received"
          />
          <AdminStatTile
            icon="star"
            :label="t('stats.tile.average_rating')"
            :value="formatStatRating(stats.volunteer.averageRating, locale)"
            :hint="stats.volunteer.averageRating !== null ? t('stats.hint.out_of_five') : t('stats.hint.no_reviews')"
            data-test="stat-average-rating"
          />
          <AdminStatTile
            icon="tag"
            :label="t('stats.tile.gatherings_created')"
            :value="num(stats.gatherings.created)"
            :hint="gatheringHint"
            data-test="stat-gatherings-created"
          />
          <AdminStatTile
            icon="wallet"
            :label="t('stats.tile.funds_raised')"
            :value="formatStatCurrency(stats.gatherings.fundsRaised, locale)"
            :hint="t('stats.hint.in_gatherings')"
            data-test="stat-funds-raised"
          />
        </div>

        <div v-else-if="stats.personInNeed" class="grid grid-cols-1 sm:grid-cols-2 md:grid-cols-3 gap-4" aria-live="polite" data-test="stats-tiles-requester">
          <AdminStatTile
            icon="check-circle"
            :label="t('stats.tile.help_received')"
            :value="num(stats.personInNeed.helpReceived)"
            :hint="
              stats.personInNeed.helpReceived !== stats.personInNeed.completedRequests
                ? t('stats.hint.completed_requests', { count: num(stats.personInNeed.completedRequests) })
                : periodHint
            "
            data-test="stat-help-received"
          />
          <AdminStatTile
            icon="plus"
            :label="t('stats.tile.requests_created')"
            :value="num(stats.personInNeed.requestsCreated)"
            :hint="periodHint"
            data-test="stat-requests-created"
          />
          <AdminStatTile
            icon="alert"
            :label="t('stats.tile.active_requests')"
            :value="num(stats.personInNeed.activeRequests)"
            :hint="t('stats.hint.now')"
            data-test="stat-active-requests"
          />
          <AdminStatTile
            icon="clock"
            :label="t('stats.tile.avg_first_response')"
            :value="responseTime(stats.personInNeed.avgFirstResponseHours)"
            :hint="t('stats.hint.avg_response')"
            data-test="stat-avg-response"
          />
          <AdminStatTile
            icon="tag"
            :label="t('stats.tile.gatherings_created')"
            :value="num(stats.gatherings.created)"
            :hint="gatheringHint"
            data-test="stat-gatherings-created"
          />
          <AdminStatTile
            icon="wallet"
            :label="t('stats.tile.funds_raised')"
            :value="formatStatCurrency(stats.gatherings.fundsRaised, locale)"
            :hint="t('stats.hint.in_gatherings')"
            data-test="stat-funds-raised"
          />
        </div>

        <!-- SRS 3.2.13.4: bar chart of completed activities per month for the last 12 months -->
        <section class="bg-almost-white rounded-3xl p-5 md:p-6 min-w-0" data-test="stats-monthly-chart">
          <h3 class="font-montserratMedium text-lg">{{ t('stats.monthly_title') }}</h3>
          <p class="text-sm text-sage mb-4">{{ t('stats.monthly_subtitle') }}</p>
          <AdminBarChart
            :title="t('stats.monthly_title')"
            :buckets="stats.monthly.map((row) => row.month)"
            granularity="month"
            :series="chartSeries"
            :empty-text="t('stats.chart_empty')"
          />
        </section>
      </template>
    </template>
  </div>
</template>

<script setup lang="ts">
// Imports
import { STATISTICS_PERIODS, type ProfileStatistics, type StatisticsPeriod } from '~/types/profile';

// Composables
const profileApi = useProfile();
const { sessionEnded } = useAuth();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();

// Data
const period = ref<StatisticsPeriod>('all');
const stats = ref<ProfileStatistics | null>(null);
const loading = ref(true);
const loadError = ref('');
let requestSeq = 0;

// Computed
const periodHint = computed(() => t(`stats.period_hint.${stats.value?.period ?? period.value}`));
const gatheringHint = computed(() => {
  if (!stats.value) return '';
  if (stats.value.gatherings.active > 0) return t('stats.hint.active_gatherings', { count: num(stats.value.gatherings.active) });
  if (stats.value.gatherings.closed > 0) return t('stats.hint.closed_gatherings', { count: num(stats.value.gatherings.closed) });
  return periodHint.value;
});
const chartSeries = computed(() => {
  if (!stats.value) return [];
  return buildMonthlyChartSeries(stats.value.monthly, {
    help: t(stats.value.role === 'volunteer' ? 'stats.series_help_provided' : 'stats.series_help_received'),
    gatherings: t('stats.series_gatherings_closed'),
  });
});

// Methods
const num = (value: number) => formatStatNumber(value, locale.value);
const responseTime = (hours: number | null) =>
  formatResponseTime(hours, locale.value, {
    minutes: (count) => t('stats.minutes', { count }),
    hours: (count) => t('stats.hours', { count }),
  });

async function load() {
  const seq = ++requestSeq;
  stats.value = null;
  loading.value = true;
  loadError.value = '';
  try {
    const result = await profileApi.statistics(period.value);
    if (seq !== requestSeq) return;
    stats.value = result;
  } catch (error) {
    if (seq !== requestSeq) return;
    const apiError = toApiError(error);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo('/login');
      return;
    }
    loadError.value = errorText(apiError, 'errors.STATISTICS_UNAVAILABLE');
  } finally {
    if (seq === requestSeq) loading.value = false;
  }
}

// Watchers
watch(period, load);

// Lifecycle
onMounted(load);
onBeforeUnmount(() => {
  requestSeq++;
});
</script>
