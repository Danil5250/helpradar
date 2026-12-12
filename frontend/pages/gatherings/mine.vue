<template>
  <div class="w-full mt-[2vh] px-4">
    <GatheringHeader v-model="sort" :title="t('gathering.mine')" :active-count="filtered ? null : activeCount" />
    <FeedFilters v-model="selection" gathering mine :total="loading ? null : items.length" />
    <LoadingSpinner v-if="loading" />
    <div v-else-if="loadError" class="my-10 text-center" role="alert">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">
        {{ errorText(loadError, filtered ? errorKey : 'errors.GATHERINGS_UNAVAILABLE') }}
      </p>
      <div>
        <AppButton variant="secondary" @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>
    <div v-else-if="!items.length" class="flex flex-col items-center my-[8%] text-center" data-test="gatherings-empty">
      <img src="~/assets/images/NothingFound.png" alt="" class="xl:w-[20vw] sm:w-[50vw] md:w-[20vw] h-auto mb-4" />
      <p class="font-montserratMedium">{{ filtered ? emptyMessage : t('gathering.mine_empty') }}</p>
    </div>
    <div v-else class="grid grid-cols-1 md:grid-cols-2 gap-6 xl:gap-10 max-w-5xl mx-auto mt-8" data-test="gatherings">
      <GatheringCard v-for="item in sorted" :key="item.id" :gathering="item" :query="filters.q" manage @updated="updated" @deleted="removed(item.id)" />
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ApiError } from '~/composables/useApi';
import type { Gathering, GatheringSort } from '~/types/gathering';

// Composables
const { selection, filters, filtered, emptyMessage, errorKey } = useFeedFilters('gatherings/mine');
const { sessionEnded } = useAuth();
const gatherings = useGatherings();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => `${t('gathering.mine')} - HelpRadar`) });

// Data
const items = ref<Gathering[]>([]);
const sort = ref<GatheringSort>('newest');
const loading = ref(true);
const loadError = ref<ApiError | null>(null);

// Computed
const activeCount = computed(() => items.value.filter((item) => item.status === 'Active').length);
const sorted = computed(() =>
  sort.value === 'urgent'
    ? [...items.value].sort((a, b) => Number(b.isUrgent && b.status === 'Active') - Number(a.isUrgent && a.status === 'Active'))
    : items.value
);

// Methods
let request = 0;
async function load() {
  const current = ++request;
  loading.value = true;
  loadError.value = null;
  try {
    const result = await gatherings.mine(filters.value);
    if (current === request) items.value = result;
  } catch (error) {
    if (current !== request) return;
    const apiError = toApiError(error);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo('/login');
      return;
    }
    loadError.value = apiError;
  } finally {
    if (current === request) loading.value = false;
  }
}

function updated(gathering: Gathering) {
  if (filtered.value) return void load();
  items.value = items.value.map((item) => (item.id === gathering.id ? gathering : item));
}

function removed(id: number) {
  items.value = items.value.filter((item) => item.id !== id);
}

watch(filters, load);
// Lifecycle
onMounted(load);
</script>
