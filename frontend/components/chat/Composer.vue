<template>
  <form class="border-t border-sand-dark px-4 xl:px-6 pt-5 pb-2" novalidate data-test="chat-composer" @submit.prevent="submit">
    <div v-if="mode" class="flex items-start gap-3 border-l-4 border-radar pl-3 mb-2 text-sm">
      <span class="flex-1 min-w-0">
        <b class="block">{{ t(editing ? 'chat.editing' : 'chat.replying') }}</b
        ><span class="block truncate">{{ mode.text || mode.attachments[0]?.name }}</span>
      </span>
      <button type="button" :aria-label="t('close')" data-test="chat-cancel-mode" @click="emit('cancel')"><AppIcon name="close" /></button>
    </div>
    <ul v-if="uploads.length" class="flex flex-col gap-1 mb-2">
      <li v-for="item in uploads" :key="item.key" class="flex items-center gap-3 rounded-lg border border-sand-dark bg-almost-white px-3 py-1 text-sm">
        <AppIcon :name="item.file.type.startsWith('image/') ? 'image' : 'file'" class="text-forest" />
        <span class="flex-1 truncate">{{ item.file.name }} · {{ formatFileSize(item.file.size, locale) }}</span>
        <span v-if="!item.attachment" class="text-sage">{{ item.percent }}%</span>
        <button type="button" :aria-label="t('delete')" @click="remove(item.key)"><AppIcon name="close" /></button>
      </li>
    </ul>
    <FieldError :text="problem" class="mb-2" />
    <div class="flex flex-wrap items-center gap-1">
      <template v-if="!editing">
        <button type="button" :class="toolClass" data-test="chat-add-media" @click="mediaInput?.click()">
          <AppIcon name="image" class="h-4 w-4" />{{ t('photo') }}
        </button>
        <button type="button" :class="toolClass" data-test="chat-add-file" @click="fileInput?.click()">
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
      <button
        type="submit"
        class="inline-flex items-center gap-2 h-[43px] rounded-full bg-forest text-almost-white px-4 md:px-5 text-sm font-bold hover:bg-forest-dark disabled:opacity-60 disabled:cursor-not-allowed"
        :disabled="!canSend"
        data-test="chat-send"
      >
        <AppIcon name="send" class="!h-4 !w-4" /><span class="sr-only md:not-sr-only">{{ t(editing ? 'save_changes' : 'chat.send') }}</span>
      </button>
    </div>
    <FileFormatsHint v-if="!editing" :kinds="['chatMedia', 'chatFile']" class="mt-2 !text-xs hidden md:block" />
  </form>
</template>

<script setup lang="ts">
// Imports
import type { Channel } from 'stream-chat';
import type { ChatMessageView } from '~/types/chat';
import { CHAT_MAX_ATTACHMENTS, CHAT_MESSAGE_MAX } from '~/utils/chat';
import { acceptOf, formatFileSize, uploadProblem, type UploadKind } from '~/utils/files';

interface Upload {
  key: number;
  file: File;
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
const problem = ref('');
const field = ref<HTMLTextAreaElement | null>(null);
const mediaInput = ref<HTMLInputElement | null>(null);
const fileInput = ref<HTMLInputElement | null>(null);

// Constants
const toolClass = 'inline-flex items-center gap-2 h-9 rounded-full border border-sand-dark bg-chat-surface px-3.5 text-sm font-bold hover:border-sage';
let nextKey = 0;

// Computed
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
  problem.value = '';
  for (const file of files) {
    const invalid = uploadProblem(file, kind);
    if (invalid) problem.value = `${file.name}: ${fieldText(invalid)}`;
    else if (uploads.value.length >= CHAT_MAX_ATTACHMENTS) problem.value = t('chat.attachments_limit', { max: CHAT_MAX_ATTACHMENTS });
    else void start(file);
  }
}

async function start(file: File) {
  const key = ++nextKey;
  const { channel } = props;
  uploads.value.push({ key, file, percent: 0, attachment: null });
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
    problem.value = t('chat.upload_failed', { name: file.name });
  }
}

function remove(key: number) {
  uploads.value = uploads.value.filter((item) => item.key !== key);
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
  uploads.value = [];
  problem.value = '';
}

// Watchers
watch(
  () => props.channel.id,
  () => {
    text.value = '';
    uploads.value = [];
    problem.value = '';
  }
);
watch(
  () => props.editing?.id,
  (id) => {
    text.value = id ? (props.editing?.text ?? '') : '';
    if (id) uploads.value = [];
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
</script>
