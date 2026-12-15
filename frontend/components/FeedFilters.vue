<template>
  <section class="mt-5 space-y-3" :aria-label="t('search.filters')">
    <div class="flex flex-col md:flex-row gap-3 md:items-center">
      <div class="relative flex-1 min-w-0">
        <AppIcon name="search" class="pointer-events-none absolute left-4 top-1/2 -translate-y-1/2 text-sage" />
        <input
          v-model="model.q"
          type="search"
          maxlength="100"
          class="w-full min-w-0 rounded-full border-2 border-sage bg-almost-white py-2 pl-11 pr-5 outline-none transition focus:border-forest focus-visible:ring-2 focus-visible:ring-olive/40"
          :class="{ '!border-radar': error }"
          :placeholder="placeholder"
          :aria-label="placeholder"
          :aria-invalid="!!error"
          data-test="keyword"
        />
      </div>
      <button
        type="button"
        class="inline-flex shrink-0 items-center justify-center gap-2 rounded-full border-2 border-forest px-5 py-2 font-montserratMedium transition focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/40"
        :class="open ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
        :aria-expanded="open"
        aria-controls="feed-filters-panel"
        data-test="toggle-filters"
        @click="open = !open"
      >
        {{ t('search.filters') }}
        <span
          v-if="activeCount"
          class="grid h-5 min-w-5 place-items-center rounded-full px-1.5 text-xs leading-none"
          :class="open ? 'bg-almost-white text-forest' : 'bg-forest text-almost-white'"
          data-test="filters-count"
          >{{ activeCount }}</span
        >
        <AppIcon name="chevron-down" class="h-4 w-4 transition-transform duration-200" :class="{ 'rotate-180': open }" />
      </button>
    </div>
    <div v-if="open" id="feed-filters-panel" class="bg-almost-white rounded-3xl p-5 space-y-5">
      <div class="flex flex-wrap gap-4 items-end">
        <div v-if="!gathering" class="grid gap-2 w-full md:w-auto">
          <label :for="ids.type">{{ t('search.type') }}</label>
          <AppSelect :id="ids.type" v-model="model.type" :options="typeOptions" data-test="filter-type" />
        </div>
        <div v-if="gathering || mine" class="grid gap-2 w-full md:w-auto">
          <label :for="ids.status">{{ t('search.status') }}</label>
          <AppSelect :id="ids.status" v-model="model.status" :options="statusOptions" data-test="filter-status" />
        </div>
        <div class="grid gap-2 w-full md:w-auto">
          <label :for="ids.period">{{ t('search.date') }}</label>
          <AppSelect :id="ids.period" v-model="model.period" :options="periodOptions" data-test="filter-period" />
        </div>
        <template v-if="model.period === 'custom'">
          <label class="grid gap-2 w-full md:w-auto">{{ t('search.from') }}<input v-model="model.from" type="date" :class="dateClass" /></label>
          <label class="grid gap-2 w-full md:w-auto">{{ t('search.to') }}<input v-model="model.to" type="date" :class="dateClass" /></label>
        </template>
        <label class="flex gap-3 items-center py-3 cursor-pointer select-none"
          ><input v-model="model.urgent" type="checkbox" class="accent-forest h-5 w-5 cursor-pointer" />{{ t('search.urgent') }}</label
        >
      </div>
      <fieldset>
        <legend class="mb-2">{{ t('enter_type_of_help') }}</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="category in categories"
            :key="category.id"
            type="button"
            class="inline-flex items-center gap-1.5 rounded-full px-3 py-1.5 border border-forest text-sm transition"
            :class="model.categories.includes(category.id) ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
            :aria-pressed="model.categories.includes(category.id)"
            @click="toggle(category.id)"
          >
            <AppIcon v-if="model.categories.includes(category.id)" name="check" class="h-3.5 w-3.5" />{{ label(category) }}
          </button>
          <button v-if="categoryError" type="button" class="underline" @click="loadCategories">{{ t('try_again') }}</button>
        </div>
      </fieldset>
      <slot />
    </div>
    <p v-if="error" role="alert" class="border-l-4 border-radar pl-3">{{ t(error) }}</p>
    <div class="flex flex-wrap items-center gap-2 text-sm">
      <button
        v-for="chip in chips"
        :key="chip.key"
        type="button"
        class="inline-flex gap-1.5 items-center rounded-full bg-forest text-almost-white px-3 py-1 hover:bg-olive transition"
        @click="chip.remove()"
      >
        {{ chip.text }} <AppIcon name="close" class="h-3.5 w-3.5" />
      </button>
      <slot name="chips" />
      <button
        v-if="resettable"
        type="button"
        class="inline-flex items-center gap-1.5 rounded-full px-3 py-1 border border-sage font-montserratMedium text-charcoal hover:border-forest hover:bg-sand transition"
        data-test="reset-filters"
        @click="reset"
      >
        <AppIcon name="close" class="h-3.5 w-3.5" />{{ t('search.reset') }}
      </button>
      <span v-if="total != null" class="ml-auto font-montserratMedium text-forest" role="status">{{ t('search.found', { count: total }) }}</span>
    </div>
  </section>
</template>

<script setup lang="ts">
import type { Category } from '~/types/announcement';
import { emptyFilters, filterError, type FeedSelection } from '~/utils/feedFilters';

const model = defineModel<FeedSelection>({ required: true });
const props = defineProps<{
  gathering?: boolean;
  mine?: boolean;
  total?: number | null;
  /** Filters kept outside the model, such as the search center, are set. */ active?: boolean;
}>();
const emit = defineEmits<{ reset: [] }>();
const { t } = useI18n();
const api = useAnnouncements();
const label = useCategoryLabel();
const categories = ref<Category[]>([]);
const categoryError = ref(false);
const open = ref(false);
const error = computed(() => filterError(model.value));
const placeholder = computed(() => t(props.gathering ? 'search.gatherings' : 'search.announcements'));
const statuses = computed(() => ['Active', 'Closed', ...(props.mine ? ['Hidden'] : []), ...(!props.gathering ? ['InProgress', 'Completed', 'Resolved'] : [])]);
const statusText = (status: string) => t(`${props.gathering ? 'gathering.status' : 'status'}.${status}`);
const periods = ['1', '3', '7', 'custom'];
const periodText = (period: string) => t('search.period_' + period);
const uid = useId();
const ids = { type: `${uid}-type`, status: `${uid}-status`, period: `${uid}-period` };
const any = computed(() => ({ value: '', label: t('search.any') }));
const typeOptions = computed(() => [any.value, { value: 'helpRequest', label: t('help_request') }, { value: 'helpOffer', label: t('help_offer') }]);
const statusOptions = computed(() => [any.value, ...statuses.value.map((status) => ({ value: status, label: statusText(status) }))]);
const periodOptions = computed(() => [any.value, ...periods.map((period) => ({ value: period, label: periodText(period) }))]);
const dateClass =
  'rounded-full border-2 border-forest bg-almost-white px-5 py-2 text-forest font-montserratMedium focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/40';
/** A custom range without dates does not narrow the feed yet. */
const periodActive = computed(() => {
  const { period, from, to } = model.value;
  return period === 'custom' ? !!(from || to) : !!period;
});
const formatDate = (value: string) => value.split('-').reverse().join('.');
const chips = computed(() => {
  const state = model.value;
  const result = state.categories.map((id) => {
    const category = categories.value.find((item) => item.id === id);
    return { key: 'category' + id, text: category ? label(category) : '#' + id, remove: () => toggle(id) };
  });
  if (state.type)
    result.push({
      key: 'type',
      text: t(state.type === 'helpRequest' ? 'help_request' : 'help_offer'),
      remove: () => {
        state.type = '';
      },
    });
  if (state.status)
    result.push({
      key: 'status',
      text: statusText(state.status),
      remove: () => {
        state.status = '';
      },
    });
  if (state.urgent)
    result.push({
      key: 'urgent',
      text: t('search.urgent'),
      remove: () => {
        state.urgent = false;
      },
    });
  if (periodActive.value)
    result.push({
      key: 'date',
      text: state.period === 'custom' ? (formatDate(state.from) || '…') + ' – ' + (formatDate(state.to) || '…') : periodText(state.period),
      remove: () => {
        state.period = '';
      },
    });
  return result;
});
/** Criteria set inside the panel; the keyword has its own field. */
const activeCount = computed(() => {
  const state = model.value;
  return state.categories.length + [state.type, state.status, periodActive.value, state.urgent].filter(Boolean).length;
});
const resettable = computed(() => props.active || !!model.value.q.trim() || activeCount.value > 0);
function toggle(id: number) {
  const ids = model.value.categories;
  model.value.categories = ids.includes(id) ? ids.filter((value) => value !== id) : [...ids, id];
}
function reset() {
  model.value = emptyFilters();
  emit('reset');
}
async function loadCategories() {
  try {
    categories.value = await api.categories();
    categoryError.value = false;
  } catch {
    categoryError.value = true;
  }
}
onMounted(loadCategories);
</script>
