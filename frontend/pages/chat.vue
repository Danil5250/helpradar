<template>
  <div class="max-w-[1184px] mx-auto mt-[2vh] font-chat">
    <div v-if="failed" class="my-16 text-center" role="alert" data-test="chat-failed">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">{{ failed }}</p>
      <div>
        <AppButton variant="secondary" @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>
    <LoadingSpinner v-else-if="!loaded" />
    <div v-else class="flex h-[calc(100vh-9rem)] min-h-[32rem] bg-almost-white rounded-[28px] overflow-hidden xl:p-8" data-test="chat">
      <div class="w-full xl:w-[348px] xl:shrink-0 xl:border-r xl:border-sand-dark" :class="{ 'hidden xl:block': current }">
        <ChatDialogList
          v-model:search="search"
          v-model:filter="filter"
          :dialogs="visible"
          :selected="selected"
          :loading="listing"
          :has-more="hasMore"
          @select="select"
          @more="refresh(false)"
        />
      </div>
      <div class="flex-1 min-w-0 xl:ml-3" :class="{ 'hidden xl:block': !current }">
        <ChatWindow v-if="current && currentDialog" :channel="current" :dialog="currentDialog" @back="select(null)" />
        <p v-else class="h-full flex items-center justify-center text-center text-sage p-8">{{ t(dialogs.size ? 'chat.choose' : 'chat.empty') }}</p>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Channel } from 'stream-chat';
import type { ChatDialog } from '~/types/chat';
import { dialogView, latestFirst } from '~/utils/chat';

// Composables
const { user, sessionEnded } = useAuth();
const chat = useChat();
const { version } = chat;

// Utils
const { t } = useI18n();
const route = useRoute();
const router = useRouter();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => `${t('chat.title')} - HelpRadar`) });

// Data
/** Every loaded dialogue; `ids` are the ones that the API returned for the current search and filter. */
const channels = shallowRef(new Map<string, Channel>());
const ids = ref<string[]>([]);
const search = ref('');
const filter = ref<'all' | 'unread'>('all');
const page = ref(1);
const hasMore = ref(false);
const listing = ref(false);
const selected = ref<string | null>(null);
const loaded = ref(false);
const failed = ref('');

// Constants
const SEARCH_DELAY_MS = 300;
const REFRESH_DELAY_MS = 500;
let controller: AbortController | undefined;
let timer: ReturnType<typeof setTimeout> | undefined;
let unsubscribe: (() => void) | undefined;
let left = false;

// Computed
const dialogs = computed(() => {
  void version.value;
  const myId = `user-${user.value?.id}`;
  return new Map<string, ChatDialog>([...channels.value].map(([id, channel]) => [id, dialogView(channel, myId)]));
});
/** A dialogue leaves "Unread" as soon as it is read, even when it is the open one. */
const visible = computed(() =>
  ids.value
    .map((id) => dialogs.value.get(id))
    .filter((dialog) => dialog !== undefined)
    .filter((dialog) => filter.value === 'all' || dialog.unread > 0)
    .sort(latestFirst)
);
const current = computed(() => (selected.value ? (channels.value.get(selected.value) ?? null) : null));
const currentDialog = computed(() => (selected.value ? (dialogs.value.get(selected.value) ?? null) : null));

// Methods
function keep(list: Channel[]) {
  channels.value = new Map([...channels.value, ...list.map((channel): [string, Channel] => [channel.id ?? '', channel])]);
}

async function fetchPage(reset: boolean) {
  controller?.abort();
  const request = new AbortController();
  controller = request;
  listing.value = true;
  try {
    const next = reset ? 1 : page.value + 1;
    const result = await chat.list({ search: search.value.trim(), unread: filter.value === 'unread', page: next }, request.signal);
    keep(await chat.dialogs(result.ids.filter((id) => !channels.value.has(id))));
    if (request.signal.aborted) return;
    ids.value = reset ? result.ids : [...new Set([...ids.value, ...result.ids])];
    page.value = next;
    hasMore.value = result.hasMore;
  } catch (error) {
    if (!request.signal.aborted) throw error;
  } finally {
    if (controller === request) listing.value = false;
  }
}

function fail(error: unknown) {
  const apiError = error instanceof ApiError ? error : null;
  if (apiError?.status === 401) {
    sessionEnded();
    void navigateTo({ path: '/login', query: { redirect: route.fullPath } });
    return;
  }
  failed.value = apiError ? errorText(apiError, 'errors.CHAT_UNAVAILABLE') : t('errors.CHAT_UNAVAILABLE');
}

async function refresh(reset: boolean) {
  try {
    await fetchPage(reset);
  } catch (error) {
    fail(error);
  }
}

function refreshLater(delay: number) {
  clearTimeout(timer);
  timer = setTimeout(() => void refresh(true), delay);
}

async function load() {
  failed.value = '';
  loaded.value = false;
  try {
    const client = await chat.connect();
    await fetchPage(true);
    const wanted = typeof route.query.channel === 'string' ? route.query.channel : null;
    if (wanted) {
      if (!channels.value.has(wanted))
        keep(
          await chat
            .dialog(wanted)
            .then((channel) => [channel])
            .catch(() => [])
        );
      selected.value = channels.value.has(wanted) ? wanted : null;
    }
    if (left) return;
    unsubscribe?.();
    // a message in a dialogue that is not in the list: a new one, or one that has just become unread
    const subscription = client.on((event) => {
      const id = event.channel_id ?? event.channel?.id;
      if (event.type === 'notification.added_to_channel' || event.type === 'notification.message_new') refreshLater(REFRESH_DELAY_MS);
      else if (event.type === 'message.new' && id && !ids.value.includes(id)) refreshLater(REFRESH_DELAY_MS);
    });
    unsubscribe = () => subscription.unsubscribe();
    loaded.value = true;
  } catch (error) {
    fail(error);
  }
}

function select(id: string | null) {
  selected.value = id;
  void router.replace({ query: id ? { channel: id } : {} });
}

// Watchers
watch(search, () => refreshLater(SEARCH_DELAY_MS));
watch(filter, () => void refresh(true));

// Lifecycle
onMounted(load);
onBeforeUnmount(() => {
  left = true;
  clearTimeout(timer);
  controller?.abort();
  unsubscribe?.();
});
</script>
