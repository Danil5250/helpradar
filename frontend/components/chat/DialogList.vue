<template>
  <div class="flex flex-col h-full min-h-0">
    <div class="p-4 border-b border-sand-dark">
      <div class="flex items-center justify-between gap-3 mb-2">
        <h1 class="font-bold text-lg">{{ t('chat.dialogs') }}</h1>
        <span
          class="inline-flex items-center gap-2 rounded-full border px-3 py-1.5 text-xs font-mono font-bold whitespace-nowrap"
          :class="status === 'online' ? 'border-[#C5DDC3] bg-[#EAF4E6] text-chat-online' : 'border-sand-dark bg-chat-surface text-sage'"
          role="status"
          data-test="chat-status"
        >
          <span class="w-2 h-2 rounded-full" :class="status === 'online' ? 'bg-chat-online' : 'bg-sage'" aria-hidden="true" />WSS ·
          {{ t(status === 'online' ? 'chat.online' : 'chat.connecting') }}
        </span>
      </div>
      <input
        v-model="search"
        type="search"
        maxlength="100"
        class="w-full h-[38px] px-3.5 border rounded-lg outline-none bg-almost-white border-[#8C8C84] placeholder:text-[#73736B] focus:border-forest"
        :placeholder="t('chat.search')"
        :aria-label="t('chat.search')"
        data-test="chat-search"
      />
      <div class="grid grid-cols-2 gap-1 mt-2" role="group" :aria-label="t('chat.dialogs')">
        <button
          v-for="option in filters"
          :key="option"
          type="button"
          class="rounded-lg border h-9 text-[13px] font-semibold transition"
          :class="filter === option ? 'bg-forest border-forest text-almost-white' : 'bg-chat-surface border-sand-dark text-charcoal hover:border-sage'"
          :aria-pressed="filter === option"
          :data-test="`chat-filter-${option}`"
          @click="filter = option"
        >
          {{ t(`chat.${option}`) }}
        </button>
      </div>
    </div>
    <ul class="flex-1 min-h-0 overflow-y-auto bg-chat-surface p-2 flex flex-col gap-1" :aria-busy="loading" data-test="chat-dialogs">
      <li v-for="dialog in dialogs" :key="dialog.id">
        <button
          type="button"
          class="w-full text-left rounded-2xl border-2 bg-almost-white p-3 shadow-sm transition"
          :class="dialog.id === selected ? 'border-forest' : 'border-almost-white hover:border-sand-dark'"
          :aria-current="dialog.id === selected"
          :data-test="`dialog-${dialog.id}`"
          @click="emit('select', dialog.id)"
        >
          <span class="flex gap-2">
            <ChatAvatar :name="dialog.partnerName" :role="dialog.partnerRole" :online="dialog.online" />
            <span class="flex-1 min-w-0">
              <span class="flex items-baseline justify-between gap-2">
                <span class="font-bold text-base leading-5 truncate">{{ dialog.partnerName }}</span>
                <span v-if="dialog.updatedAt" class="text-[13px] font-mono text-[#5F6B66] whitespace-nowrap">{{ chatTime(dialog.updatedAt, locale) }}</span>
              </span>
              <ChatRoleBadge :role="dialog.partnerRole" />
            </span>
          </span>
          <span class="block truncate rounded-lg bg-[#EEF3E4] text-forest-dark text-[13px] leading-[22px] font-semibold px-2 mt-1.5"
            >#{{ dialog.subjectId }} · {{ dialog.subjectTitle }}</span
          >
          <span class="flex items-center justify-between gap-2 mt-1.5">
            <span class="text-sm leading-[18px]" :class="dialog.unread ? 'truncate' : 'line-clamp-2 break-words'">{{
              dialog.preview || t('chat.no_messages')
            }}</span>
            <span
              v-if="dialog.unread"
              class="inline-flex items-center justify-center min-w-[22px] h-[22px] px-1 rounded-full bg-radar text-charcoal text-xs font-bold"
              :aria-label="t('chat.unread_count', { count: dialog.unread })"
              >{{ dialog.unread }}</span
            >
          </span>
        </button>
      </li>
      <li v-if="!dialogs.length && !loading" class="text-center text-sage py-10 px-4" data-test="chat-empty">
        {{ t(search.trim() ? 'chat.nothing_found' : filter === 'unread' ? 'chat.no_unread' : 'chat.empty') }}
      </li>
      <li v-if="hasMore" class="text-center py-2">
        <button type="button" class="text-sm font-semibold underline text-forest" :disabled="loading" data-test="chat-more" @click="emit('more')">
          {{ t('show_more') }}
        </button>
      </li>
    </ul>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ChatDialog } from '~/types/chat';
import { chatTime } from '~/utils/chat';

// Props
const search = defineModel<string>('search', { required: true });
const filter = defineModel<'all' | 'unread'>('filter', { required: true });
defineProps<{ dialogs: ChatDialog[]; selected: string | null; loading: boolean; hasMore: boolean }>();

// Emits
const emit = defineEmits<{ select: [id: string]; more: [] }>();

// Composables
const { status } = useChat();

// Utils
const { t, locale } = useI18n();

// Constants
const filters = ['all', 'unread'] as const;
</script>
