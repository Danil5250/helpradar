<template>
  <AdminShell :title="t('admin.moderation.title')" :subtitle="t('admin.moderation.subtitle', { count: total })">
    <div class="flex flex-col md:flex-row md:flex-wrap gap-3 mb-6">
      <AppSelect v-model="type" :options="typeOptions" :prefix="t('admin.moderation.type')" data-test="queue-type" />
      <AppSelect v-model="reason" :options="reasonOptions" :prefix="t('admin.moderation.reason')" data-test="queue-reason" />
      <AppSelect v-model="sort" :options="sortOptions" :prefix="t('sort_by')" data-test="queue-sort" />
      <div class="flex flex-wrap items-center gap-2">
        <label class="sr-only" for="queue-from">{{ t('admin.dashboard.from') }}</label>
        <input
          id="queue-from"
          v-model="from"
          type="date"
          :max="to || undefined"
          class="h-11 min-w-0 flex-1 border-2 border-sage rounded-full px-4 bg-almost-white"
        />
        <span aria-hidden="true">–</span>
        <label class="sr-only" for="queue-to">{{ t('admin.dashboard.to') }}</label>
        <input
          id="queue-to"
          v-model="to"
          type="date"
          :min="from || undefined"
          class="h-11 min-w-0 flex-1 border-2 border-sage rounded-full px-4 bg-almost-white"
        />
      </div>
      <AppButton v-if="filtered" variant="secondary" @click="reset">{{ t('admin.reset_filters') }}</AppButton>
    </div>

    <p v-if="problem" class="mb-6 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && items.length === 0" />

    <div v-else-if="items.length === 0 && !problem" class="bg-almost-white rounded-3xl p-10 text-center" data-test="queue-empty">
      <AppIcon name="check-circle" class="h-10 w-10 text-forest mx-auto mb-3" />
      <p class="font-montserratMedium text-lg">{{ t('admin.moderation.empty') }}</p>
      <p class="text-sm text-sage mt-1">{{ t('admin.moderation.empty_hint') }}</p>
    </div>

    <ul v-else class="flex flex-col gap-3" data-test="queue-list">
      <li v-for="item in items" :key="`${item.targetType}:${item.targetId}`">
        <NuxtLink
          :to="`/admin/moderation/${item.targetType}/${item.targetId}`"
          class="group block bg-almost-white rounded-3xl p-5 border-2 border-transparent hover:border-olive transition"
          :data-test="`queue-${item.targetType}-${item.targetId}`"
        >
          <div class="flex flex-col md:flex-row md:items-center gap-4">
            <div class="min-w-0 flex-1">
              <div class="flex flex-wrap items-center gap-2 mb-2">
                <span class="rounded-full bg-sage text-almost-white text-xs px-3 py-0.5">{{ t(`admin.type.${item.targetType}`) }}</span>
                <AdminStatusBadge v-if="item.target" :status="item.target.status" />
                <span v-if="item.flagged" class="inline-flex items-center gap-1 rounded-full bg-radar/15 text-charcoal text-xs px-3 py-0.5"
                  ><AppIcon name="alert" class="h-3.5 w-3.5" />{{ t('admin.moderation.flagged') }}</span
                >
              </div>
              <p class="font-montserratMedium text-lg break-words group-hover:text-forest">{{ item.target?.label || t('admin.moderation.unavailable') }}</p>
              <p v-if="item.target?.ownerName && item.targetType !== 'User'" class="text-sm text-sage">
                {{ t('admin.moderation.author', { name: item.target.ownerName }) }}
              </p>
              <div v-if="item.reasons.length" class="flex flex-wrap gap-1.5 mt-2">
                <span v-for="code in item.reasons" :key="code" class="rounded-full border border-sand-dark text-xs px-2.5 py-0.5">{{
                  t(`report.reasons.${code}`)
                }}</span>
              </div>
            </div>
            <div class="flex md:flex-col items-center md:items-end gap-3 md:gap-1 shrink-0 text-sm">
              <span class="inline-flex items-center gap-1.5 font-montserratMedium" :class="item.complaints ? 'text-charcoal' : 'text-sage'"
                ><AppIcon name="flag" class="h-4 w-4" />{{ t('admin.moderation.complaints', { count: item.complaints }) }}</span
              >
              <span class="text-sage">{{ formatDateTime(item.lastActivityAt) }}</span>
              <span v-if="item.lock" class="inline-flex items-center gap-1 text-xs" :class="item.lock.mine ? 'text-forest' : 'text-red-800'"
                ><AppIcon name="lock" class="h-3.5 w-3.5" />{{
                  item.lock.mine ? t('admin.moderation.locked_by_you') : t('admin.moderation.locked_by', { name: item.lock.adminName })
                }}</span
              >
            </div>
          </div>
        </NuxtLink>
      </li>
    </ul>
    <div v-if="hasMore" class="flex justify-center mt-6">
      <AppButton variant="secondary" :loading="loading" @click="load(false)">{{ t('show_more') }}</AppButton>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import { COMPLAINT_REASONS, MODERATED_TYPES, type ComplaintReason, type ModeratedType, type QueueItem } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const badge = useAdminBadge();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.moderation.title')} - HelpRadar`) });

// Data
const type = ref<ModeratedType | ''>('');
const reason = ref<ComplaintReason | ''>('');
const sort = ref<'date' | 'complaints'>('date');
const from = ref('');
const to = ref('');
const items = ref<QueueItem[]>([]);
const total = ref(0);
const page = ref(1);
const loading = ref(false);
const problem = ref('');

// Computed
const typeOptions = computed(() => [
  { value: '' as const, label: t('admin.moderation.all_types') },
  ...MODERATED_TYPES.map((value) => ({ value, label: t(`admin.type.${value}`) })),
]);
const reasonOptions = computed(() => [
  { value: '' as const, label: t('admin.moderation.all_reasons') },
  ...COMPLAINT_REASONS.map((value) => ({ value, label: t(`report.reasons.${value}`) })),
]);
const sortOptions = computed(() => [
  { value: 'date' as const, label: t('admin.moderation.sort_date') },
  { value: 'complaints' as const, label: t('admin.moderation.sort_complaints') },
]);
const filtered = computed(() => !!(type.value || reason.value || from.value || to.value));
const hasMore = computed(() => items.value.length < total.value);

// Methods
function formatDateTime(value: string) {
  return new Date(value).toLocaleString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { dateStyle: 'short', timeStyle: 'short' });
}
function reset() {
  type.value = '';
  reason.value = '';
  from.value = '';
  to.value = '';
}

async function load(fresh = true) {
  loading.value = true;
  problem.value = '';
  try {
    const next = fresh ? 1 : page.value + 1;
    const result = await admin.queue({
      page: next,
      sort: sort.value,
      ...(type.value ? { type: type.value } : {}),
      ...(reason.value ? { reason: reason.value } : {}),
      ...(from.value ? { from: from.value } : {}),
      ...(to.value ? { to: to.value } : {}),
    });
    items.value = fresh ? result.items : [...items.value, ...result.items];
    total.value = result.total;
    page.value = next;
    if (!filtered.value) badge.value = result.total;
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

// Watchers
watch([type, reason, sort, from, to], () => load());

// Lifecycle
onMounted(() => load());
</script>
