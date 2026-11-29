<template>
  <div class="flex flex-col h-full min-h-0">
    <div class="p-4">
      <div class="flex items-center justify-between gap-3 mb-3">
        <h1 class="font-montserratRegular font-bold text-lg">{{ t('chat.dialogs') }}</h1>
        <span
          class="inline-flex items-center gap-2 rounded-full border px-3 py-1 text-xs whitespace-nowrap"
          :class="status === 'online' ? 'border-olive/40 bg-olive/10 text-forest' : 'border-sand-dark bg-sand/40 text-sage'"
          role="status"
          data-test="chat-status"
        >
          <span class="w-2 h-2 rounded-full" :class="status === 'online' ? 'bg-forest' : 'bg-sage'" aria-hidden="true" />{{
            t(status === 'online' ? 'chat.online' : 'chat.connecting')
          }}
        </span>
      </div>
      <input
        v-model="search"
        type="search"
        class="w-full px-3 py-2 border-2 rounded-lg outline-none bg-almost-white border-sage focus:border-forest"
        :placeholder="t('chat.search')"
        :aria-label="t('chat.search')"
        data-test="chat-search"
      />
      <div class="grid grid-cols-2 gap-2 mt-3" role="group" :aria-label="t('chat.dialogs')">
        <button
          v-for="option in filters"
          :key="option"
          type="button"
          class="rounded-lg border-2 px-2 py-2 text-sm font-montserratRegular font-bold transition"
          :class="filter === option ? 'bg-forest border-forest text-almost-white' : 'bg-sand/40 border-sand text-charcoal hover:border-sage'"
          :aria-pressed="filter === option"
          :data-test="`chat-filter-${option}`"
          @click="filter = option"
        >
          {{ t(`chat.${option}`) }}
        </button>
      </div>
    </div>
    <ul class="flex-1 min-h-0 overflow-y-auto bg-sand/40 p-2 flex flex-col gap-2" data-test="chat-dialogs">
      <li v-for="dialog in visible" :key="dialog.id">
        <button
          type="button"
          class="w-full text-left rounded-xl border-2 bg-almost-white p-3 transition"
          :class="dialog.id === selected ? 'border-forest' : 'border-sand hover:border-sage'"
          :aria-current="dialog.id === selected"
          :data-test="`dialog-${dialog.id}`"
          @click="emit('select', dialog.id)"
        >
          <span class="flex gap-3">
            <ChatAvatar :name="dialog.partnerName" :role="dialog.partnerRole" :online="dialog.online" />
            <span class="flex-1 min-w-0">
              <span class="flex items-baseline justify-between gap-2">
                <span class="font-montserratRegular font-bold truncate">{{ dialog.partnerName }}</span>
                <span v-if="dialog.updatedAt" class="text-xs text-sage whitespace-nowrap">{{ chatTime(dialog.updatedAt, locale) }}</span>
              </span>
              <ChatRoleBadge :role="dialog.partnerRole" />
            </span>
          </span>
          <span class="block truncate rounded-full bg-olive/10 text-forest text-xs font-montserratRegular font-bold px-3 py-1 mt-2"
            >#{{ dialog.subjectId }} · {{ dialog.subjectTitle }}</span
          >
          <span class="flex items-center justify-between gap-2 mt-2">
            <span class="text-sm truncate">{{ dialog.preview || t('chat.no_messages') }}</span>
            <span
              v-if="dialog.unread"
              class="inline-flex items-center justify-center min-w-[1.5rem] h-6 px-1 rounded-full bg-radar text-charcoal text-xs font-bold"
              :aria-label="t('chat.unread_count', { count: dialog.unread })"
              >{{ dialog.unread }}</span
            >
          </span>
        </button>
      </li>
      <li v-if="!visible.length" class="text-center text-sage py-10 px-4" data-test="chat-empty">
        {{ t(dialogs.length ? 'chat.nothing_found' : 'chat.empty') }}
      </li>
    </ul>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ChatDialog } from '~/types/chat';
import { chatTime } from '~/utils/chat';

// Props
const props = defineProps<{ dialogs: ChatDialog[]; selected: string | null }>();

// Emits
const emit = defineEmits<{ select: [id: string] }>();

// Composables
const { status } = useChat();

// Utils
const { t, locale } = useI18n();

// Data
const search = ref('');
const filter = ref<'all' | 'unread'>('all');

// Constants
const filters = ['all', 'unread'] as const;

// Computed
const visible = computed(() => {
  const needle = search.value.trim().toLowerCase();
  return props.dialogs.filter(
    (dialog) =>
      (filter.value === 'all' || dialog.unread > 0 || dialog.id === props.selected) &&
      (!needle || `${dialog.partnerName} #${dialog.subjectId} ${dialog.subjectTitle}`.toLowerCase().includes(needle))
  );
});
</script>
