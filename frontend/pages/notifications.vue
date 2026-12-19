<template>
  <div class="max-w-screen-lg mx-auto px-4 mt-[2vh] pb-8">
    <div class="flex flex-col md:flex-row md:flex-wrap md:items-center md:justify-between gap-4">
      <h1 class="font-kharkiv text-h5 sm:text-h3 xl:text-h2 break-words">{{ t('notifications.title') }}</h1>
      <AppButton v-if="unreadCount > 0" variant="secondary" size="sm" block class="md:w-auto max-w-full" data-test="notifications-read-all" @click="readAll">
        <AppIcon name="check" />{{ t('notifications.mark_all_read') }}
      </AppButton>
    </div>

    <div class="mt-6 inline-flex rounded-full border-2 border-forest overflow-hidden bg-almost-white" role="tablist" :aria-label="t('notifications.title')">
      <button
        type="button"
        role="tab"
        :aria-selected="filter === 'all'"
        class="px-5 py-2 text-sm font-montserratMedium transition"
        :class="filter === 'all' ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
        data-test="notifications-filter-all"
        @click="setFilter('all')"
      >
        {{ t('notifications.all') }}
      </button>
      <button
        type="button"
        role="tab"
        :aria-selected="filter === 'unread'"
        class="px-5 py-2 text-sm font-montserratMedium transition inline-flex items-center gap-2"
        :class="filter === 'unread' ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
        data-test="notifications-filter-unread"
        @click="setFilter('unread')"
      >
        <span>{{ t('notifications.unread') }}</span>
        <span
          v-if="unreadCount > 0"
          class="inline-flex min-w-[1.25rem] h-5 items-center justify-center rounded-full bg-radar px-1 text-xs font-bold leading-none text-charcoal"
          >{{ unreadCount > 99 ? '99+' : unreadCount }}</span
        >
      </button>
    </div>

    <LoadingSpinner v-if="initialLoading" class="mt-8" />

    <p v-else-if="problem" class="mt-6 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3 text-sm" role="alert">{{ problem }}</p>

    <div v-else-if="rows.length === 0" class="mt-6 bg-almost-white rounded-3xl p-8 md:p-10 text-center" data-test="notifications-empty">
      <AppIcon name="bell" class="h-10 w-10 text-sage mx-auto mb-3" />
      <p class="font-montserratMedium text-base text-charcoal">{{ t(filter === 'unread' ? 'notifications.empty_unread' : 'notifications.empty') }}</p>
    </div>

    <ul v-else class="mt-6 flex flex-col gap-3" data-test="notifications-list">
      <li
        v-for="item in rows"
        :key="item.id"
        class="bg-almost-white rounded-3xl border-2 p-4 md:p-5 transition"
        :class="!item.readAt ? 'border-olive/50' : 'border-transparent'"
        :data-test="`notification-item-${item.id}`"
      >
        <div class="flex flex-col md:flex-row md:items-start gap-3">
          <div class="flex items-start gap-3 min-w-0 flex-1">
            <span class="mt-2 h-2.5 w-2.5 shrink-0 rounded-full" :class="!item.readAt ? 'bg-radar' : 'bg-sand-dark'" aria-hidden="true" />
            <div class="min-w-0 flex-1">
              <p class="font-montserratMedium text-base text-charcoal break-words">{{ localizedItem(item, locale).title }}</p>
              <p class="mt-1 text-sm text-charcoal/90 leading-relaxed break-words">{{ localizedItem(item, locale).body }}</p>
              <p class="mt-2 text-xs text-sage">{{ formatDateTime(item.createdAt) }}</p>
            </div>
          </div>
          <div class="flex flex-col md:flex-row gap-2 md:shrink-0">
            <AppButton v-if="item.link" variant="secondary" size="sm" block class="md:w-auto max-w-full" @click="openItem(item)">
              {{ t('notifications.open') }}
            </AppButton>
            <AppButton v-else-if="!item.readAt" variant="secondary" size="sm" block class="md:w-auto max-w-full" @click="markOne(item.id)">
              {{ t('notifications.mark_all_read') }}
            </AppButton>
          </div>
        </div>
      </li>
    </ul>

    <div v-if="hasMore && !initialLoading" class="mt-6 flex justify-center">
      <AppButton variant="secondary" :loading="loadingMore" data-test="notifications-load-more" @click="loadMore">{{ t('show_more') }}</AppButton>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { NotificationItem } from '~/types/notification';

definePageMeta({ middleware: 'auth' });

// Composables
const { unreadCount, fetchPage, markRead, markAllRead, localizedItem } = useNotifications();
const { sessionEnded } = useAuth();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => t('notifications.helmet')) });

// Data
const filter = ref<'all' | 'unread'>('all');
const rows = ref<NotificationItem[]>([]);
const page = ref(1);
const hasMore = ref(false);
const initialLoading = ref(true);
const loadingMore = ref(false);
const problem = ref('');

// Methods
const formatDateTime = (iso: string) =>
  new Date(iso).toLocaleString(locale.value === 'en' ? 'en-GB' : 'uk-UA', {
    dateStyle: 'medium',
    timeStyle: 'short',
  });

async function load(reset = true) {
  if (reset) {
    initialLoading.value = true;
    page.value = 1;
  } else {
    loadingMore.value = true;
  }
  problem.value = '';
  try {
    const result = await fetchPage(page.value, filter.value === 'unread');
    rows.value = reset ? result.items : [...rows.value, ...result.items];
    hasMore.value = result.hasMore;
  } catch (failure) {
    const apiError = toApiError(failure);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo('/login');
      return;
    }
    problem.value = errorText(apiError, 'errors.SERVER_ERROR');
  } finally {
    initialLoading.value = false;
    loadingMore.value = false;
  }
}

function setFilter(next: 'all' | 'unread') {
  if (filter.value === next) return;
  filter.value = next;
  void load(true);
}

function loadMore() {
  page.value += 1;
  void load(false);
}

async function markOne(id: number) {
  await markRead(id).catch(() => undefined);
  const now = new Date().toISOString();
  if (filter.value === 'unread') {
    rows.value = rows.value.filter((item) => item.id !== id);
  } else {
    rows.value = rows.value.map((item) => (item.id === id ? { ...item, readAt: now } : item));
  }
}

async function openItem(item: NotificationItem) {
  if (!item.readAt) {
    await markOne(item.id);
  }
  if (item.link) {
    await navigateTo(item.link);
  }
}

async function readAll() {
  await markAllRead().catch(() => undefined);
  const now = new Date().toISOString();
  if (filter.value === 'unread') {
    rows.value = [];
    hasMore.value = false;
  } else {
    rows.value = rows.value.map((item) => (item.readAt ? item : { ...item, readAt: now }));
  }
}

// Lifecycle
onMounted(() => load(true));
</script>
