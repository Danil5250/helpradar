<template>
  <div
    v-if="attachment.kind === 'call'"
    class="flex flex-wrap items-center justify-between gap-3 rounded-xl border border-sand-dark bg-almost-white px-3 py-2 text-charcoal"
  >
    <span class="flex items-center gap-2 font-bold"><AppIcon name="video" class="text-forest" />{{ t('chat.call') }}</span>
    <button
      type="button"
      class="h-[38px] rounded-full bg-radar text-almost-white px-3.5 text-sm font-bold hover:brightness-95 disabled:opacity-60"
      :disabled="locked"
      data-test="call-join"
      @click="emit('join', attachment.callId)"
    >
      {{ t('chat.call_join') }}
    </button>
  </div>
  <figure v-else-if="attachment.kind === 'image'" class="max-w-xs rounded-xl border border-sand-dark bg-chat-surface p-1 text-charcoal">
    <a :href="attachment.url" target="_blank" rel="noopener noreferrer" :aria-label="t('open_photo')">
      <img
        :src="attachment.url"
        :alt="attachment.name"
        class="w-full max-h-64 object-contain rounded-lg bg-almost-white"
        loading="lazy"
        data-test="chat-image"
      />
    </a>
    <figcaption class="flex items-center justify-between gap-2 px-1 pt-1 text-xs">
      <span class="truncate">{{ details }}</span>
      <span v-if="attachment.cleaned" class="rounded bg-olive/15 text-forest font-mono font-bold px-1.5 py-0.5 whitespace-nowrap" :title="t('chat.exif_hint')"
        >EXIF 0</span
      >
    </figcaption>
  </figure>
  <figure v-else-if="attachment.kind === 'video'" class="max-w-xs rounded-xl border border-sand-dark bg-chat-surface p-1 text-charcoal">
    <video :src="attachment.url" controls preload="metadata" class="w-full max-h-64 rounded-lg" data-test="chat-video" />
    <figcaption class="px-1 pt-1 text-xs truncate">{{ details }}</figcaption>
  </figure>
  <div v-else class="rounded-xl border border-sand-dark bg-almost-white px-3 py-2 text-charcoal">
    <div class="flex flex-wrap md:flex-nowrap items-center gap-3">
      <AppIcon name="file" class="text-forest" />
      <span class="flex-1 min-w-[8rem]">
        <span class="block font-bold text-sm truncate">{{ attachment.name }}</span>
        <span v-if="attachment.size" class="block text-[13px] font-mono text-[#5F6B66]">{{ formatFileSize(attachment.size, locale) }}</span>
      </span>
      <a
        :href="attachment.url"
        :download="attachment.name"
        target="_blank"
        rel="noopener noreferrer"
        class="rounded-full border border-sand-dark bg-chat-surface inline-flex items-center h-[38px] px-3.5 text-sm font-bold hover:border-sage"
        data-test="chat-download"
        >{{ t('chat.download') }}</a
      >
    </div>
    <audio v-if="attachment.kind === 'audio'" :src="attachment.url" controls preload="none" class="w-full mt-2" />
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ChatAttachmentView } from '~/types/chat';
import { formatFileSize } from '~/utils/files';

// Props
const props = withDefaults(defineProps<{ attachment: ChatAttachmentView; locked?: boolean }>(), { locked: false });

// Emits
const emit = defineEmits<{ join: [callId: string] }>();

// Utils
const { t, locale } = useI18n();

// Computed
const details = computed(() =>
  props.attachment.size ? `${props.attachment.name} · ${formatFileSize(props.attachment.size, locale.value)}` : props.attachment.name
);
</script>
