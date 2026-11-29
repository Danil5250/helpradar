<template>
  <div class="max-w-screen-xl mx-auto mt-[2vh]">
    <div v-if="failed" class="my-16 text-center" role="alert" data-test="chat-failed">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">{{ failed }}</p>
      <div>
        <AppButton has-outline @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>
    <LoadingSpinner v-else-if="!loaded" />
    <div v-else class="flex h-[calc(100vh-9rem)] min-h-[32rem] bg-almost-white rounded-3xl overflow-hidden xl:p-5" data-test="chat">
      <div class="w-full xl:w-[22rem] xl:border-r-2 xl:border-sand" :class="{ 'hidden xl:block': current }">
        <ChatDialogList :dialogs="dialogs" :selected="selected" @select="select" />
      </div>
      <div class="flex-1 min-w-0" :class="{ 'hidden xl:block': !current }">
        <ChatWindow v-if="current && currentDialog" :channel="current" :dialog="currentDialog" @back="select(null)" />
        <p v-else class="h-full flex items-center justify-center text-center text-sage p-8">{{ t(dialogs.length ? 'chat.choose' : 'chat.empty') }}</p>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Channel } from 'stream-chat';
import { dialogView } from '~/utils/chat';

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
const channels = shallowRef<Channel[]>([]);
const selected = ref<string | null>(null);
const loaded = ref(false);
const failed = ref('');

// Constants
const missing = new Set<string>();

// Computed
const dialogs = computed(() => {
  void version.value;
  const myId = `user-${user.value?.id}`;
  return channels.value
    .map((channel) => dialogView(channel, myId))
    .sort((a, b) => Number(b.updatedAt !== null && b.updatedAt > (a.updatedAt ?? '')) - Number(a.updatedAt !== null && a.updatedAt > (b.updatedAt ?? '')));
});
const current = computed(() => channels.value.find((channel) => channel.id === selected.value) ?? null);
const currentDialog = computed(() => dialogs.value.find((dialog) => dialog.id === selected.value) ?? null);

// Methods
async function add(id: string) {
  if (missing.has(id) || channels.value.some((channel) => channel.id === id)) return;
  missing.add(id);
  try {
    const channel = await chat.dialog(id);
    channels.value = [channel, ...channels.value.filter((item) => item.id !== id)];
  } catch {
    if (selected.value === id) selected.value = null;
  } finally {
    missing.delete(id);
  }
}

async function load() {
  failed.value = '';
  loaded.value = false;
  try {
    channels.value = await chat.dialogs();
    const wanted = typeof route.query.channel === 'string' ? route.query.channel : null;
    if (wanted) {
      selected.value = wanted;
      await add(wanted);
    }
    loaded.value = true;
  } catch (error) {
    const apiError = error instanceof ApiError ? error : null;
    if (apiError?.status === 401) {
      sessionEnded();
      await navigateTo({ path: '/login', query: { redirect: route.fullPath } });
      return;
    }
    failed.value = apiError ? errorText(apiError, 'errors.CHAT_UNAVAILABLE') : t('errors.CHAT_UNAVAILABLE');
  }
}

function select(id: string | null) {
  selected.value = id;
  void router.replace({ query: id ? { channel: id } : {} });
}

// Lifecycle
let stop: (() => void) | undefined;
let left = false;
onMounted(async () => {
  await load();
  if (!loaded.value || left) return;
  // a dialogue that the other person has just started
  const client = await chat.connect();
  const subscription = client.on((event) => {
    if ((event.type === 'notification.added_to_channel' || event.type === 'notification.message_new') && event.channel?.id) void add(event.channel.id);
  });
  stop = () => subscription.unsubscribe();
  if (left) stop();
});
onBeforeUnmount(() => {
  left = true;
  stop?.();
});
</script>
