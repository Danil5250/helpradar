<template>
  <div class="px-4">
    <div class="flex flex-col md:flex-row md:items-center md:justify-between gap-4 mt-[2vh]">
      <div>
        <h1 class="font-kharkiv text-h5 sm:text-h3 xl:text-h2 break-words">{{ t('my_announcements') }}</h1>
        <p v-if="!filtered" class="text-sm text-sage mt-1" data-test="active-count">{{ t('active_count', { count: activeCount, max: 10 }) }}</p>
      </div>
      <AppButton v-if="canPublish" to="/add-announcement"><AppIcon name="plus" />{{ role === 'volunteer' ? t('offer_help') : t('create_request') }}</AppButton>
    </div>

    <FeedFilters v-model="selection" mine :total="loading ? null : items.length" />
    <LoadingSpinner v-if="loading" />

    <div v-else-if="loadError" class="my-10 text-center" role="alert">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">
        {{ errorText(loadError, filtered ? errorKey : 'errors.LIST_UNAVAILABLE') }}
      </p>
      <div>
        <AppButton variant="secondary" @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>

    <div v-else-if="items.length === 0" class="flex flex-col items-center justify-center my-[8%] text-center" data-test="mine-empty">
      <img src="~/assets/images/NothingFound.png" alt="" class="xl:w-[20vw] sm:w-[50vw] md:w-[20vw] h-auto mb-4" />
      <p class="font-montserratMedium">{{ filtered ? emptyMessage : t('no_own_announcements') }}</p>
    </div>

    <div v-else class="grid sm:grid-cols-1 md:grid-cols-2 xl:grid-cols-3 gap-6 mt-8" data-test="mine-list">
      <div v-for="item in items" :key="item.id">
        <AnnouncementCard :announcement="item" :query="filters.q" show-status>
          <template #actions>
            <p v-if="item.status === 'Active' && hoursLeft(item.expiresAt) <= 24" class="text-center">
              <span class="bg-radar text-charcoal font-bold rounded-full px-3 py-1 text-sm" data-test="expires-soon">{{ t('expires_soon') }}</span>
            </p>
            <p v-if="['Closed', 'Resolved'].includes(item.status) && item.republishUntil" class="text-sm text-sage text-center">
              {{ t('republish_until', { date: formatDate(item.republishUntil, locale) }) }}
            </p>
            <AnnouncementOwnerActions
              :id="item.id"
              :actions="item.allowedActions"
              :delete-blocked-by-ongoing-help="item.deleteBlockedByOngoingHelp"
              @updated="updated"
              @deleted="load"
              @refresh="load"
            />
          </template>
        </AnnouncementCard>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ApiError } from '~/composables/useApi';
import type { AnnouncementDetails, OwnAnnouncementItem } from '~/types/announcement';

// Composables
const { selection, filters, filtered, emptyMessage, errorKey } = useFeedFilters('my-announcements');
const { canPublish, role, sessionEnded } = useAuth();
const announcements = useAnnouncements();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => t('helmet_mine')) });

// Data
const items = ref<OwnAnnouncementItem[]>([]);
const loading = ref(true);
const loadError = ref<ApiError | null>(null);

// Computed
const activeCount = computed(() => items.value.filter((item) => item.status === 'Active').length);

// Methods
let request = 0;
async function load() {
  const current = ++request;
  loading.value = true;
  loadError.value = null;
  try {
    const result = await announcements.mine(filters.value);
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

function updated(_announcement: AnnouncementDetails) {
  void load();
}

watch(filters, load);
// Lifecycle
onMounted(load);
</script>
