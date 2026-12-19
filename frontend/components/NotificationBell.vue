<template>
  <div ref="container" class="relative">
    <button
      type="button"
      class="relative inline-flex h-10 w-10 items-center justify-center rounded-full text-charcoal transition hover:bg-sand/70 hover:text-forest focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-olive/60"
      :aria-label="t('notifications.title')"
      :aria-expanded="open"
      aria-haspopup="dialog"
      data-test="notifications-bell"
      @click="toggle"
    >
      <AppIcon name="bell" class="h-5 w-5" />
      <span
        v-if="unreadCount > 0"
        class="absolute -top-0.5 -right-0.5 inline-flex min-w-[1.25rem] h-5 items-center justify-center rounded-full bg-radar px-1 text-xs font-bold leading-none text-charcoal"
        data-test="notifications-badge"
        >{{ unreadCount > 99 ? '99+' : unreadCount }}</span
      >
    </button>

    <div
      v-if="open"
      role="dialog"
      :aria-label="t('notifications.title')"
      class="absolute right-0 top-full mt-3 z-40 w-96 max-w-[calc(100vw-2rem)] overflow-hidden rounded-3xl border-2 border-forest bg-almost-white shadow-lg"
      data-test="notifications-dropdown"
    >
      <div class="flex flex-wrap items-center justify-between gap-2 border-b border-sand px-5 py-3.5">
        <p class="font-montserratMedium text-base text-charcoal">{{ t('notifications.title') }}</p>
        <button
          v-if="unreadCount > 0"
          type="button"
          class="text-xs font-montserratMedium text-forest underline hover:text-forest-dark"
          data-test="notifications-dropdown-read-all"
          @click="readAll"
        >
          {{ t('notifications.mark_all_read') }}
        </button>
      </div>

      <div class="max-h-96 overflow-y-auto">
        <div v-if="loading && previewItems.length === 0" class="flex justify-center py-8">
          <LoadingSpinner />
        </div>
        <p v-else-if="previewItems.length === 0" class="px-5 py-8 text-center text-sm text-sage" data-test="notifications-dropdown-empty">
          {{ t('notifications.empty') }}
        </p>
        <ul v-else class="divide-y divide-sand">
          <li v-for="item in previewItems" :key="item.id">
            <button
              type="button"
              class="w-full px-5 py-3.5 text-left transition hover:bg-sand/40"
              :class="!item.readAt ? 'bg-olive/5' : ''"
              @click="openItem(item)"
            >
              <div class="flex items-start gap-2.5">
                <span class="mt-1.5 h-2 w-2 shrink-0 rounded-full" :class="!item.readAt ? 'bg-radar' : 'bg-transparent'" aria-hidden="true" />
                <div class="min-w-0 flex-1">
                  <p class="text-sm font-montserratMedium text-charcoal break-words">{{ localizedItem(item, locale).title }}</p>
                  <p class="mt-0.5 text-xs text-sage line-clamp-2 break-words">{{ localizedItem(item, locale).body }}</p>
                  <p class="mt-1 text-xs text-sage/80">{{ formatTime(item.createdAt) }}</p>
                </div>
              </div>
            </button>
          </li>
        </ul>
      </div>

      <div class="border-t border-sand px-5 py-3 text-center">
        <NuxtLink
          to="/notifications"
          class="inline-block text-sm font-montserratMedium text-forest underline hover:text-forest-dark"
          data-test="notifications-view-all"
          @click="open = false"
        >
          {{ t('notifications.view_all') }}
        </NuxtLink>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { NotificationItem } from '~/types/notification';

// Composables
const { isAuthenticated } = useAuth();
const { unreadCount, items, loading, refreshCount, fetchPage, markRead, markAllRead, localizedItem } = useNotifications();

// Utils
const { t, locale } = useI18n();
const route = useRoute();

// Data
const open = ref(false);
const container = ref<HTMLElement | null>(null);
let timer: ReturnType<typeof setInterval> | null = null;

// Computed
const previewItems = computed(() => items.value.slice(0, 8));

// Methods
const formatTime = (iso: string) =>
  new Date(iso).toLocaleString(locale.value === 'en' ? 'en-GB' : 'uk-UA', {
    dateStyle: 'short',
    timeStyle: 'short',
  });

async function toggle() {
  open.value = !open.value;
  if (open.value) {
    await fetchPage(1, false).catch(() => undefined);
  }
}

async function openItem(item: NotificationItem) {
  if (!item.readAt) {
    await markRead(item.id).catch(() => undefined);
  }
  open.value = false;
  if (item.link) {
    await navigateTo(item.link);
  }
}

async function readAll() {
  await markAllRead().catch(() => undefined);
}

function onClickOutside(event: MouseEvent) {
  if (!open.value || !container.value) return;
  if (!container.value.contains(event.target as Node)) open.value = false;
}

function onKeydown(event: KeyboardEvent) {
  if (event.key === 'Escape' && open.value) open.value = false;
}

function onVisibilityChange() {
  if (document.visibilityState === 'visible' && isAuthenticated.value) {
    void refreshCount();
  }
}

function startPolling() {
  stopPolling();
  if (!isAuthenticated.value) return;
  void refreshCount();
  timer = setInterval(() => {
    if (document.visibilityState === 'visible' && isAuthenticated.value) {
      void refreshCount();
    }
  }, 20_000);
}

function stopPolling() {
  if (timer) {
    clearInterval(timer);
    timer = null;
  }
}

// Watchers
watch(
  () => route.fullPath,
  () => {
    open.value = false;
  }
);
watch(isAuthenticated, (signedIn) => {
  if (signedIn) startPolling();
  else {
    open.value = false;
    stopPolling();
  }
});

// Lifecycle
onMounted(() => {
  startPolling();
  document.addEventListener('click', onClickOutside);
  document.addEventListener('keydown', onKeydown);
  document.addEventListener('visibilitychange', onVisibilityChange);
});
onBeforeUnmount(() => {
  stopPolling();
  document.removeEventListener('click', onClickOutside);
  document.removeEventListener('keydown', onKeydown);
  document.removeEventListener('visibilitychange', onVisibilityChange);
});
</script>
