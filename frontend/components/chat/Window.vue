<template>
  <section class="flex flex-col h-full min-h-0" :aria-label="dialog.partnerName">
    <header class="flex items-center gap-2 px-4 xl:px-6 py-5">
      <button type="button" class="xl:hidden text-forest" :aria-label="t('back')" data-test="chat-back" @click="emit('back')">
        <AppIcon name="chevron-down" class="rotate-90" />
      </button>
      <ChatAvatar :name="dialog.partnerName" :role="dialog.partnerRole" :online="dialog.online" />
      <div class="flex-1 min-w-0">
        <p class="flex flex-wrap md:flex-nowrap items-center gap-x-2.5">
          <NuxtLink :to="`/users/${dialog.partnerId.replace('user-', '')}`" class="font-bold text-lg leading-6 truncate hover:text-forest">{{
            dialog.partnerName
          }}</NuxtLink>
          <ChatRoleBadge :role="dialog.partnerRole" />
        </p>
        <p class="text-sm leading-5 text-[#5F6B66]" aria-live="polite" data-test="chat-presence">
          {{ t(typing ? 'chat.typing' : dialog.online ? 'chat.online' : 'chat.offline') }}
        </p>
      </div>
      <div class="flex gap-1">
        <button
          type="button"
          class="inline-flex items-center gap-2 h-[38px] rounded-full border border-radar bg-radar text-almost-white px-3 md:px-3.5 text-sm font-bold hover:brightness-95 disabled:opacity-60 disabled:cursor-not-allowed"
          :disabled="blocked || calling"
          :aria-label="t('chat.video_call')"
          data-test="chat-call"
          @click="startCall"
        >
          <AppIcon name="video" class="!h-4 !w-4" /><span class="hidden md:inline">{{ t('chat.video_call') }}</span>
        </button>
        <button
          type="button"
          class="inline-flex items-center gap-2 h-[38px] rounded-full border border-chat-danger text-chat-danger px-3 md:px-3.5 text-sm font-bold hover:bg-red-50 disabled:opacity-60"
          :disabled="blocking || !context"
          :aria-label="t(blockedByMe ? 'chat.unblock' : 'chat.block')"
          data-test="chat-block"
          @click="blockedByMe ? toggleBlock() : (confirming = 'block')"
        >
          <AppIcon name="shield" class="!h-4 !w-4" /><span class="hidden md:inline">{{ t(blockedByMe ? 'chat.unblock' : 'chat.block') }}</span>
        </button>
      </div>
    </header>

    <div class="flex flex-col items-start gap-2 border-y border-sand-dark bg-chat-surface px-4 xl:px-6 py-2">
      <p class="flex flex-wrap items-center gap-x-2 gap-y-1 max-w-full">
        <span class="rounded-md bg-forest text-almost-white text-xs leading-[22px] font-mono font-bold px-2">#{{ dialog.subjectId }}</span>
        <b class="text-sm truncate max-w-full">{{ context?.title || dialog.subjectTitle }}</b>
        <span
          v-if="context?.exactLocation && !context.isOwner"
          class="rounded-full bg-[#E3EBE6] text-[#2F4A3E] text-[13px] leading-[22px] font-semibold px-2"
          data-test="chat-distance"
          >{{ place }}</span
        >
      </p>
      <NuxtLink
        v-if="context?.available"
        :to="subjectLink"
        class="inline-flex items-center h-[38px] rounded-full border border-sand-dark px-3.5 text-sm font-bold hover:border-sage"
        data-test="chat-subject"
        >{{ t(context.type === 'gathering' ? 'gathering.details' : 'chat.subject_details') }}</NuxtLink
      >
    </div>

    <div
      ref="scroller"
      class="flex-1 min-h-0 overflow-y-auto bg-chat-surface px-4 xl:px-6 py-3"
      data-test="chat-messages"
      @scroll="onScroll"
      @load.capture="onMediaLoad"
    >
      <p v-if="loadingOlder" class="text-center text-sage text-sm py-2" role="status">{{ t('loading') }}</p>
      <ol class="flex flex-col gap-3" role="log" :aria-label="t('chat.messages')">
        <ChatMessage
          v-for="message in messages"
          :key="message.id"
          :locked="blocked"
          :message="message"
          @react="(type, mine) => react(message.id, type, mine)"
          @reply="startReply(message)"
          @edit="startEdit(message)"
          @remove="askRemove(message)"
          @retry="retry(message.id)"
          @join="callId = $event"
        />
      </ol>
      <p v-if="!messages.length" class="text-center text-sage py-10">{{ t('chat.start') }}</p>
    </div>

    <p v-if="problem" class="border-l-4 border-radar bg-almost-white px-3 py-2" role="alert" data-test="chat-problem">{{ problem }}</p>
    <p v-if="blocked" class="p-4 text-center text-sage border-t border-sand-dark" data-test="chat-blocked">
      {{ t(blockedByMe ? 'chat.blocked_hint' : 'chat.blocked_by_partner') }}
    </p>
    <ChatComposer v-else :channel="channel" :editing="editing" :replying="replying" @send="send" @typing="keystroke" @cancel="cancelMode" />

    <ModalAsk
      :is-open="confirming !== null"
      :title="t(confirming === 'block' ? 'chat.block' : 'chat.delete_title')"
      :message="t(confirming === 'block' ? 'chat.block_confirm' : 'chat.delete_confirm', { name: dialog.partnerName })"
      @confirm="confirmed"
      @close="confirming = null"
    />
    <ChatCall v-if="callId" :call-id="callId" :partner-name="dialog.partnerName" @close="callId = null" />
  </section>
</template>

<script setup lang="ts">
// Imports
import type { Channel } from 'stream-chat';
import type { ChatContext, ChatDialog, ChatMessageView } from '~/types/chat';
import { messageView } from '~/utils/chat';
import { deviceMapPosition } from '~/utils/map';
import { straightDistanceKm, type RoutePoint } from '~/utils/routing';

// Props
const props = defineProps<{ channel: Channel; dialog: ChatDialog }>();

// Emits
const emit = defineEmits<{ back: [] }>();

// Composables
const { user } = useAuth();
const chat = useChat();
const { version } = chat;

// Utils
const { t, locale } = useI18n();

// Data
const scroller = ref<HTMLElement | null>(null);
const context = ref<ChatContext | null>(null);
const position = ref<RoutePoint | null>(null);
const editing = ref<ChatMessageView | null>(null);
const replying = ref<ChatMessageView | null>(null);
const removing = ref<ChatMessageView | null>(null);
const confirming = ref<'block' | 'delete' | null>(null);
const blocking = ref(false);
const calling = ref(false);
const callId = ref<string | null>(null);
const problem = ref('');
const loadingOlder = ref(false);
const hasOlder = ref(true);

// Constants
const PAGE = 25;
const NEAR_BOTTOM = 120;
let atBottom = true;

// Computed
const myId = computed(() => `user-${user.value?.id}`);
const messages = computed<ChatMessageView[]>(() => {
  void version.value;
  const readAt = props.channel.state.read[props.dialog.partnerId]?.last_read;
  return props.channel.state.messages.filter((message) => !message.parent_id).map((message) => messageView(message, myId.value, readAt ?? null));
});
/** The API freezes the dialogue, and Stream tells both sides about it at once. */
const blocked = computed(() => {
  void version.value;
  return (
    (props.channel.data as { frozen?: boolean } | undefined)?.frozen === true || context.value?.blockedByMe === true || context.value?.blockedByPartner === true
  );
});
const blockedByMe = computed(() => context.value?.blockedByMe === true);
const typing = computed(() => {
  void version.value;
  return Object.keys(props.channel.state.typing).includes(props.dialog.partnerId);
});
const subjectLink = computed(() => (context.value?.type === 'gathering' ? `/gatherings/${context.value.id}` : `/main/announcement/${context.value?.id}`));
const place = computed(() => {
  const point = context.value?.exactLocation;
  const distance = point && position.value ? straightDistanceKm(position.value, { lat: point.latitude, lng: point.longitude }) : null;
  return distance === null ? t('route.exact_location_open') : `${t('route.exact_location_open')} · ${formatDistance(distance, locale.value)}`;
});

// Methods
async function attempt(action: () => Promise<unknown>, message: string): Promise<boolean> {
  problem.value = '';
  try {
    await action();
    return true;
  } catch {
    problem.value = t(message);
    return false;
  } finally {
    version.value += 1;
  }
}

async function scrollToEnd() {
  await nextTick();
  scroller.value?.scrollTo({ top: scroller.value.scrollHeight });
}

function markRead() {
  if (!document.hidden && props.channel.countUnread() > 0) void props.channel.markRead().catch(() => undefined);
}

async function open() {
  const { channel } = props;
  context.value = null;
  problem.value = '';
  callId.value = null;
  cancelMode();
  hasOlder.value = true;
  atBottom = true;
  void scrollToEnd();
  markRead();
  await loadContext();
}

async function loadContext() {
  const { channel } = props;
  const loaded = await chat.context(channel.id ?? '').catch(() => null);
  if (channel === props.channel) context.value = loaded ?? context.value;
}

/** The distance never asks for permission by itself. */
async function findPosition() {
  try {
    const permission = await navigator.permissions.query({ name: 'geolocation' });
    if (permission.state === 'granted') position.value = await deviceMapPosition(navigator.geolocation);
  } catch {
    // the profile city below is the fallback.
  }
  position.value ??= cityCoordinates(user.value?.city);
}

/** A photo gets its height only when it has loaded. */
function onMediaLoad() {
  if (atBottom) void scrollToEnd();
}

async function onScroll() {
  const element = scroller.value;
  if (!element) return;
  atBottom = element.scrollHeight - element.scrollTop - element.clientHeight < NEAR_BOTTOM;
  const first = props.channel.state.messages[0];
  if (element.scrollTop > 80 || loadingOlder.value || !hasOlder.value || !first) return;
  loadingOlder.value = true;
  const height = element.scrollHeight;
  try {
    const page = await props.channel.query({ messages: { limit: PAGE, id_lt: first.id } });
    hasOlder.value = page.messages.length === PAGE;
    version.value += 1;
    await nextTick();
    element.scrollTop += element.scrollHeight - height;
  } catch {
    problem.value = t('chat.load_failed');
  } finally {
    loadingOlder.value = false;
  }
}

/** The message is shown at once; a failed one stays in the list with "Try again". */
async function deliver(message: Record<string, any>) {
  const { channel } = props;
  const local = { ...message, user: channel.getClient().user, created_at: new Date(), type: 'regular' };
  channel.state.addMessageSorted({ ...local, status: 'sending' } as never, true);
  atBottom = true;
  version.value += 1;
  void scrollToEnd();
  try {
    const { message: saved } = await channel.sendMessage(message as never);
    // Stream answers a message to a frozen dialogue with a successful response of the type "error"
    if (saved.type === 'error') throw new Error('The message was refused');
  } catch {
    channel.state.addMessageSorted({ ...local, status: 'failed' } as never);
    problem.value = t('chat.send_failed');
  }
  version.value += 1;
}

async function send(text: string, attachments: Record<string, unknown>[]) {
  problem.value = '';
  void props.channel.stopTyping().catch(() => undefined);
  if (editing.value) {
    const { id } = editing.value;
    editing.value = null;
    await attempt(() => props.channel.getClient().partialUpdateMessage(id, { set: { text } }), 'chat.send_failed');
    return;
  }
  const quoted = replying.value;
  replying.value = null;
  await deliver({ id: `${myId.value}-${crypto.randomUUID()}`, text, attachments, ...(quoted ? { quoted_message_id: quoted.id } : {}) });
}

function retry(id: string) {
  const message = props.channel.state.messages.find((item) => item.id === id);
  if (!message) return;
  problem.value = '';
  void deliver({
    id,
    text: message.text,
    attachments: message.attachments,
    ...(message.quoted_message_id ? { quoted_message_id: message.quoted_message_id } : {}),
  });
}

function react(id: string, type: string, mine: boolean) {
  return attempt(() => (mine ? props.channel.deleteReaction(id, type) : props.channel.sendReaction(id, { type })), 'chat.action_failed');
}

function startReply(message: ChatMessageView) {
  editing.value = null;
  replying.value = message;
}

function startEdit(message: ChatMessageView) {
  replying.value = null;
  editing.value = message;
}

function askRemove(message: ChatMessageView) {
  removing.value = message;
  confirming.value = 'delete';
}

function cancelMode() {
  editing.value = null;
  replying.value = null;
}

function keystroke() {
  void props.channel.keystroke().catch(() => undefined);
}

async function toggleBlock() {
  const id = props.channel.id ?? '';
  blocking.value = true;
  await attempt(async () => {
    const state = await chat.setBlocked(id, !blockedByMe.value);
    if (context.value && id === props.channel.id) context.value = { ...context.value, ...state };
  }, 'chat.action_failed');
  blocking.value = false;
}

async function confirmed() {
  const action = confirming.value;
  confirming.value = null;
  if (action === 'block') return toggleBlock();
  const message = removing.value;
  if (message) await attempt(() => props.channel.getClient().deleteMessage(message.id), 'chat.action_failed');
}

/** The invitation is a message, so the other person can join from the dialogue. */
async function startCall() {
  calling.value = true;
  const id = crypto.randomUUID();
  const sent = await attempt(
    () => props.channel.sendMessage({ text: '', attachments: [{ type: 'call', call_id: id, title: t('chat.call') } as never] }),
    'chat.send_failed'
  );
  calling.value = false;
  if (sent) callId.value = id;
}

// Watchers
watch(() => props.channel, open);
watch(
  () => (void version.value, (props.channel.data as { frozen?: boolean } | undefined)?.frozen === true),
  () => void loadContext()
);
watch(blocked, (now) => {
  if (!now) return;
  callId.value = null;
  cancelMode();
});
watch(
  () => messages.value.at(-1)?.id,
  () => {
    if (atBottom) void scrollToEnd();
    markRead();
  }
);

// Lifecycle
onMounted(() => {
  void open();
  void findPosition();
  document.addEventListener('visibilitychange', markRead);
});
onBeforeUnmount(() => document.removeEventListener('visibilitychange', markRead));
</script>
