<template>
  <form class="border-t border-sand-dark px-4 xl:px-6 pt-5 pb-2" novalidate data-test="chat-composer" @submit.prevent="submit">
    <div v-if="mode" class="flex items-start gap-3 border-l-4 border-radar pl-3 mb-2 text-sm">
      <span class="flex-1 min-w-0">
        <b class="block">{{ t(editing ? 'chat.editing' : 'chat.replying') }}</b
        ><span class="block truncate">{{ mode.text || mode.attachments[0]?.name }}</span>
      </span>
      <button type="button" :aria-label="t('close')" data-test="chat-cancel-mode" @click="emit('cancel')"><AppIcon name="close" /></button>
    </div>
    <ul v-if="uploads.length" class="flex flex-col gap-1.5 mb-2" data-test="chat-uploads">
      <li v-for="item in uploads" :key="item.key" class="flex items-center gap-3 rounded-xl border border-sand-dark bg-almost-white px-2 py-1.5 text-sm">
        <!-- a photo is previewed before it is sent; other files show their kind -->
        <img
          v-if="item.preview"
          :src="item.preview"
          alt=""
          class="h-10 w-10 shrink-0 rounded-lg object-cover bg-chat-surface"
          data-test="chat-upload-preview"
        />
        <span v-else class="h-10 w-10 shrink-0 rounded-lg bg-chat-surface flex items-center justify-center text-forest"><AppIcon name="file" /></span>
        <span class="flex-1 min-w-0">
          <span class="block truncate">{{ item.file.name }}</span>
          <span class="block text-xs text-sage"
            >{{ formatFileSize(item.file.size, locale) }}<template v-if="!item.attachment"> · {{ item.percent }}%</template></span
          >
          <span v-if="!item.attachment" class="block h-1 mt-1 rounded-full bg-sand overflow-hidden" aria-hidden="true">
            <span class="block h-full bg-forest transition-all" :style="{ width: `${item.percent}%` }" />
          </span>
        </span>
        <button type="button" class="p-1 text-sage hover:text-charcoal" :aria-label="`${t('delete')}: ${item.file.name}`" @click="remove(item.key)">
          <AppIcon name="close" />
        </button>
      </li>
    </ul>
    <ul v-if="problems.length" class="mb-2 flex flex-col gap-1" role="alert" data-test="chat-upload-problems">
      <li v-for="item in problems" :key="item" class="text-charcoal text-sm border-l-4 border-radar pl-2">{{ item }}</li>
    </ul>
    <div class="flex flex-wrap items-center gap-1">
      <template v-if="!editing">
        <button type="button" :class="toolClass" :disabled="full" :title="full ? limitText : undefined" data-test="chat-add-media" @click="mediaInput?.click()">
          <AppIcon name="image" class="h-4 w-4" />{{ t('photo') }}
        </button>
        <button type="button" :class="toolClass" :disabled="full" :title="full ? limitText : undefined" data-test="chat-add-file" @click="fileInput?.click()">
          <AppIcon name="clip" class="h-4 w-4" />{{ t('chat.file') }}
        </button>
        <input
          ref="mediaInput"
          type="file"
          multiple
          class="hidden"
          :aria-label="t('upload.chatMedia')"
          :accept="acceptOf('chatMedia')"
          data-test="chat-media-input"
          @change="pick($event, 'chatMedia')"
        />
        <input
          ref="fileInput"
          type="file"
          multiple
          class="hidden"
          :aria-label="t('upload.chatFile')"
          :accept="acceptOf('chatFile')"
          data-test="chat-file-input"
          @change="pick($event, 'chatFile')"
        />
      </template>
      <textarea
        ref="field"
        v-model="text"
        rows="1"
        class="flex-1 min-w-[10rem] mx-1 max-h-40 placeholder:whitespace-nowrap placeholder:text-ellipsis placeholder:overflow-hidden resize-none rounded-3xl border border-[#8C8C84] bg-almost-white px-3.5 py-2 placeholder:text-[#73736B] outline-none focus:border-forest"
        :placeholder="t('chat.placeholder')"
        :aria-label="t('chat.placeholder')"
        :maxlength="CHAT_MESSAGE_MAX"
        data-test="chat-text"
        @input="emit('typing')"
        @keydown.enter.exact="onEnter"
      />
      <AppButton type="submit" :disabled="!canSend" data-test="chat-send">
        <AppIcon name="send" /><span class="sr-only md:not-sr-only">{{ t(editing ? 'save_changes' : 'chat.send') }}</span>
      </AppButton>
    </div>
    <!-- SRS 3.2.17: the limits are always in sight, the formats one tap away -->
    <details v-if="!editing" class="group mt-2 text-xs text-sage" data-test="chat-limits">
      <summary class="inline-flex cursor-pointer list-none items-center gap-1.5 hover:text-forest [&::-webkit-details-marker]:hidden">
        <AppIcon name="info" class="h-3.5 w-3.5" />
        <span :class="{ 'text-red-800 font-bold': full }">{{
          t('chat.limits_summary', { count: uploads.length, max: CHAT_MAX_ATTACHMENTS, size: maxMegabytes('chatFile') })
        }}</span>
        <AppIcon name="chevron-down" class="h-3.5 w-3.5 transition group-open:rotate-180" />
      </summary>
      <div class="mt-2 rounded-xl bg-chat-surface px-3 py-2 space-y-1 text-charcoal">
        <FileFormatsHint :kinds="['chatMedia', 'chatFile']" class="!text-xs !text-charcoal" />
        <p>{{ limitText }}</p>
        <p>{{ t('chat.limits_privacy') }}</p>
      </div>
    </details>
  </form>
</template>

<script setup lang="ts">
// Imports
import type { Channel } from 'stream-chat';
import type { ChatMessageView } from '~/types/chat';
import { CHAT_MAX_ATTACHMENTS, CHAT_MESSAGE_MAX } from '~/utils/chat';
import { acceptOf, formatFileSize, maxMegabytes, pickFiles, type UploadKind } from '~/utils/files';

interface Upload {
  key: number;
  file: File;
  /** local address of a photo for its preview before sending */
  preview: string;
  percent: number;
  attachment: Record<string, unknown> | null;
}

// Props
const props = defineProps<{ channel: Channel; editing: ChatMessageView | null; replying: ChatMessageView | null }>();

// Emits
const emit = defineEmits<{ send: [text: string, attachments: Record<string, unknown>[]]; typing: []; cancel: [] }>();

// Composables
const chat = useChat();

// Utils
const { t, locale } = useI18n();
const fieldText = useFieldErrorText();

// Data
const text = ref('');
const uploads = ref<Upload[]>([]);
const problems = ref<string[]>([]);
const field = ref<HTMLTextAreaElement | null>(null);
const mediaInput = ref<HTMLInputElement | null>(null);
const fileInput = ref<HTMLInputElement | null>(null);

// Constants
const toolClass =
  'inline-flex items-center gap-2 h-9 rounded-full border border-sand-dark bg-chat-surface px-3.5 text-sm font-bold hover:border-sage disabled:opacity-50 disabled:cursor-not-allowed';
let nextKey = 0;

// Computed
const full = computed(() => uploads.value.length >= CHAT_MAX_ATTACHMENTS);
const limitText = computed(() => t('chat.attachments_limit', { max: CHAT_MAX_ATTACHMENTS }));
const mode = computed(() => props.editing ?? props.replying);
const canSend = computed(() =>
  props.editing
    ? text.value.trim() !== '' || props.editing.attachments.length > 0
    : uploads.value.every((item) => item.attachment) && (text.value.trim() !== '' || uploads.value.length > 0)
);

// Methods
async function pick(event: Event, kind: UploadKind) {
  const target = event.target as HTMLInputElement;
  const files = Array.from(target.files ?? []);
  target.value = '';
  const { accepted, rejected } = pickFiles(files, uploads.value.length, kind, CHAT_MAX_ATTACHMENTS);
  problems.value = rejected.map(({ name, reason }) => {
    if (reason === 'TOO_MANY') return `${name}: ${limitText.value}`;
    // the size limit is named, so the user knows how much is allowed
    if (reason === 'FILE_TOO_LARGE') return `${name}: ${t('chat.too_large', { size: maxMegabytes(kind) })}`;
    return `${name}: ${fieldText(reason)}`;
  });
  for (const file of accepted) void start(file);
}

async function start(file: File) {
  const key = ++nextKey;
  const { channel } = props;
  uploads.value.push({ key, file, preview: file.type.startsWith('image/') ? URL.createObjectURL(file) : '', percent: 0, attachment: null });
  const find = () => uploads.value.find((item) => item.key === key);
  try {
    const attachment = await chat.upload(channel, file, (percent) => {
      const item = find();
      if (item) item.percent = percent;
    });
    const item = find();
    if (item) item.attachment = attachment;
  } catch {
    if (!find()) return;
    remove(key);
    problems.value = [...problems.value, t('chat.upload_failed', { name: file.name })];
  }
}

function remove(key: number) {
  release(uploads.value.filter((item) => item.key === key));
  uploads.value = uploads.value.filter((item) => item.key !== key);
}

/** the local previews are freed once their files leave the composer */
function release(items: Upload[]) {
  for (const item of items) if (item.preview) URL.revokeObjectURL(item.preview);
}

function clear() {
  release(uploads.value);
  uploads.value = [];
}

function onEnter(event: KeyboardEvent) {
  if (event.isComposing) return;
  event.preventDefault();
  submit();
}

function submit() {
  if (!canSend.value) return;
  emit(
    'send',
    text.value.trim(),
    uploads.value.map((item) => item.attachment).filter((item) => item !== null)
  );
  text.value = '';
  clear();
  problems.value = [];
}

// Watchers
watch(
  () => props.channel.id,
  () => {
    text.value = '';
    clear();
    problems.value = [];
  }
);
watch(
  () => props.editing?.id,
  (id) => {
    text.value = id ? (props.editing?.text ?? '') : '';
    if (id) clear();
  }
);
watch(
  () => mode.value?.id,
  (id) => id && field.value?.focus()
);
watch(text, async () => {
  await nextTick();
  if (!field.value) return;
  field.value.style.height = 'auto';
  // an empty field keeps one row, whatever the length of the placeholder
  if (text.value) field.value.style.height = `${field.value.scrollHeight + 2}px`;
});

// Lifecycle
onBeforeUnmount(clear);
</script>
