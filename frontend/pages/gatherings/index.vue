<template>
  <div class="w-full mt-[2vh] px-4">
    <GatheringHeader v-model="sort" :title="t('gathering.title')" :active-count="activeCount" />
    <FeedFilters v-model="selection" gathering :total="loading ? null : total" />
    <LoadingSpinner v-if="!loaded && !loadError" />
    <div v-if="items.length" class="grid grid-cols-1 md:grid-cols-2 gap-6 xl:gap-10 max-w-5xl mx-auto mt-8" data-test="gatherings">
      <GatheringCard v-for="item in items" :key="item.id" :gathering="item" :query="filters.q" />
    </div>
    <div v-else-if="loaded && !loadError" class="flex flex-col items-center my-[8%] text-center" data-test="gatherings-empty">
      <img src="~/assets/images/NothingFound.png" alt="" class="xl:w-[20vw] sm:w-[50vw] md:w-[20vw] h-auto mb-4" />
      <p class="font-montserratMedium">{{ filtered ? emptyMessage : t('gathering.empty') }}</p>
    </div>
    <div v-if="loadError" class="my-10 text-center" role="alert">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">
        {{ errorText(loadError, filtered ? errorKey : 'errors.GATHERINGS_UNAVAILABLE') }}
      </p>
      <div>
        <AppButton variant="secondary" @click="load(items.length === 0)">{{ t('try_again') }}</AppButton>
      </div>
    </div>
    <div v-else-if="hasMore" class="flex justify-center mt-8">
      <AppButton :loading="loading" data-test="show-more" @click="load(false)">{{ t('show_more') }}</AppButton>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ApiError } from '~/composables/useApi';
import type { Gathering, GatheringSort } from '~/types/gathering';

// Composables
const { selection, filters, filtered, emptyMessage, errorKey } = useFeedFilters('gatherings/index');
const gatherings = useGatherings();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => t('gathering.helmet')) });

// Data
const items = ref<Gathering[]>([]);
const sort = ref<GatheringSort>('newest');
const page = ref(1);
const hasMore = ref(false);
const total = ref(0);
const activeCount = ref(0);
const loading = ref(false);
const loaded = ref(false);
const loadError = ref<ApiError | null>(null);

// Constants
let request = 0;

// Methods
async function load(reset: boolean) {
  const current = ++request;
  loading.value = true;
  loadError.value = null;
  if (reset) {
    items.value = [];
    hasMore.value = false;
    loaded.value = false;
  }
  const next = reset ? 1 : page.value + 1;
  try {
    const result = await gatherings.list({ ...filters.value, page: next, sort: sort.value });
    if (current !== request) return;
    // a gathering published meanwhile shifts the pages, so the same one may come twice
    const known = new Set(reset ? [] : items.value.map((item) => item.id));
    items.value = reset ? result.items : [...items.value, ...result.items.filter((item) => !known.has(item.id))];
    page.value = next;
    hasMore.value = result.hasMore;
    activeCount.value = result.activeCount;
    total.value = result.total;
  } catch (error) {
    if (current === request) loadError.value = toApiError(error);
  } finally {
    if (current === request) {
      loading.value = false;
      loaded.value = true;
    }
  }
}

// Watchers
watch([sort, filters], () => load(true));

// Lifecycle
onMounted(() => load(true));
</script>
