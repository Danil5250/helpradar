<template>
  <section class="mt-5 space-y-3" :aria-label="t('search.filters')">
    <div class="flex flex-wrap gap-3 items-center">
      <input
        v-model="model.q"
        type="search"
        maxlength="100"
        class="sm:flex-1 min-w-0 w-full rounded-full border-2 border-sage bg-almost-white px-5 py-2 focus:border-forest"
        :placeholder="placeholder"
        :aria-label="placeholder"
        :aria-invalid="!!error"
        data-test="keyword"
      />
      <button
        type="button"
        class="rounded-full border-2 border-forest text-forest font-montserratMedium px-5 py-2 hover:bg-sand"
        :aria-expanded="open"
        @click="open = !open"
      >
        {{ t('search.filters') }} {{ open ? '−' : '+' }}
      </button>
      <button type="button" class="text-forest underline underline-offset-4" data-test="reset-filters" @click="reset">{{ t('search.reset') }}</button>
    </div>
    <div v-if="open" class="bg-almost-white rounded-2xl p-4 space-y-4">
      <div class="flex flex-wrap gap-4 items-end">
        <label v-if="!gathering" class="grid gap-1"
          >{{ t('search.type') }}
          <select v-model="model.type" class="rounded-lg border border-sage px-3 py-2">
            <option value="">{{ t('search.any') }}</option>
            <option value="helpRequest">{{ t('help_request') }}</option>
            <option value="helpOffer">{{ t('help_offer') }}</option>
          </select>
        </label>
        <label v-if="gathering || mine" class="grid gap-1"
          >{{ t('search.status') }}
          <select v-model="model.status" class="rounded-lg border border-sage px-3 py-2">
            <option value="">{{ t('search.any') }}</option>
            <option v-for="status in statuses" :key="status" :value="status">{{ statusText(status) }}</option>
          </select>
        </label>
        <label class="grid gap-1"
          >{{ t('search.date') }}
          <select v-model="model.period" class="rounded-lg border border-sage px-3 py-2">
            <option value="">{{ t('search.any') }}</option>
            <option v-for="period in periods" :key="period" :value="period">{{ periodText(period) }}</option>
          </select>
        </label>
        <template v-if="model.period === 'custom'">
          <label class="grid gap-1">{{ t('search.from') }}<input v-model="model.from" type="date" class="rounded-lg border border-sage px-3 py-2" /></label>
          <label class="grid gap-1">{{ t('search.to') }}<input v-model="model.to" type="date" class="rounded-lg border border-sage px-3 py-2" /></label>
        </template>
        <label class="flex gap-2 items-center py-2"
          ><input v-model="model.urgent" type="checkbox" class="accent-forest h-5 w-5" />{{ t('search.urgent') }}</label
        >
      </div>
      <fieldset>
        <legend class="mb-2 font-montserratMedium">{{ t('enter_type_of_help') }}</legend>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="category in categories"
            :key="category.id"
            type="button"
            class="rounded-full px-3 py-1 border border-forest text-sm"
            :class="model.categories.includes(category.id) ? 'bg-forest text-white' : 'text-forest'"
            :aria-pressed="model.categories.includes(category.id)"
            @click="toggle(category.id)"
          >
            {{ label(category) }}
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
        class="inline-flex gap-2 items-center rounded-full bg-forest text-almost-white px-3 py-1"
        @click="chip.remove()"
      >
        {{ chip.text }} <span aria-hidden="true">×</span>
      </button>
      <slot name="chips" />
      <span v-if="total != null" class="font-montserratMedium text-forest" role="status">{{ t('search.found', { count: total }) }}</span>
    </div>
  </section>
</template>

<script setup lang="ts">
import type { Category } from '~/types/announcement';
import { emptyFilters, filterError, type FeedSelection } from '~/utils/feedFilters';

const model = defineModel<FeedSelection>({ required: true });
const props = defineProps<{ gathering?: boolean; mine?: boolean; total?: number | null }>();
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
  if (state.period)
    result.push({
      key: 'date',
      text: state.period === 'custom' ? (state.from || '…') + ' – ' + (state.to || '…') : periodText(state.period),
      remove: () => {
        state.period = '';
      },
    });
  return result;
});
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
