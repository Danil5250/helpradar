<template>
  <li class="flex flex-col group" :class="message.mine ? 'items-end' : 'items-start'" :data-test="`message-${message.id}`">
    <div
      class="max-w-[85%] rounded-2xl border break-words"
      :class="[
        message.mine ? 'bg-forest border-forest text-almost-white' : 'bg-almost-white border-sand-dark',
        onlyAttachments ? 'p-1.5' : 'px-4 py-3',
        { 'opacity-60': message.sending },
      ]"
    >
      <p v-if="message.deleted" class="italic text-sm" :class="{ 'text-sage': !message.mine }">{{ t('chat.deleted') }}</p>
      <template v-else>
        <blockquote v-if="message.quoted" class="border-l-4 border-radar pl-2 mb-2 text-sm">
          <b class="block">{{ message.quoted.author }}</b
          ><span class="line-clamp-2">{{ message.quoted.text }}</span>
        </blockquote>
        <p v-if="message.text" class="whitespace-pre-line">{{ message.text }}</p>
        <div v-if="message.attachments.length" class="flex flex-col gap-2" :class="{ 'mt-2': message.text }">
          <ChatAttachment
            v-for="(attachment, index) in message.attachments"
            :key="index"
            :attachment="attachment"
            :locked="locked"
            @join="emit('join', $event)"
          />
        </div>
      </template>
    </div>
    <div v-if="message.reactions.length" class="flex gap-1 mt-1">
      <button
        v-for="reaction in message.reactions"
        :key="reaction.type"
        type="button"
        class="rounded-full border bg-almost-white px-2 text-sm"
        :class="reaction.mine ? 'border-forest' : 'border-sand-dark'"
        :disabled="locked"
        :aria-pressed="reaction.mine"
        @click="emit('react', reaction.type, reaction.mine)"
      >
        {{ REACTIONS[reaction.type] }} {{ reaction.count }}
      </button>
    </div>
    <!-- the actions float beside the time on wide screens, so they neither move it nor take a line -->
    <div class="flex flex-wrap items-center gap-x-3 mt-1 max-w-full text-xs text-[#5F6B66] min-h-[1.5rem]" :class="{ 'justify-end text-right': message.mine }">
      <span class="font-mono text-[13px]">{{ chatTime(message.createdAt, locale) }}</span>
      <span v-if="message.edited && !message.deleted">{{ t('chat.edited') }}</span>
      <span v-if="message.mine && !message.failed && !message.sending" data-test="message-read">{{ t(message.read ? 'chat.read' : 'chat.sent') }}</span>
      <button v-if="message.failed" type="button" class="font-bold text-charcoal underline" @click="emit('retry')">{{ t('chat.retry') }}</button>
      <span
        v-else-if="!message.deleted && !message.sending && !locked"
        class="flex flex-wrap items-center gap-2 xl:opacity-0 xl:group-hover:opacity-100 xl:group-focus-within:opacity-100 transition-opacity"
        :class="{ 'justify-end xl:order-first': message.mine }"
      >
        <button
          v-for="(emoji, type) in REACTIONS"
          :key="type"
          type="button"
          :aria-label="t('chat.react', { emoji })"
          :data-test="`react-${type}`"
          @click="emit('react', type, isMine(type))"
        >
          {{ emoji }}
        </button>
        <button type="button" class="underline hover:text-forest" data-test="message-reply" @click="emit('reply')">{{ t('chat.reply') }}</button>
        <template v-if="message.mine">
          <button type="button" class="underline hover:text-forest" data-test="message-edit" @click="emit('edit')">{{ t('edit') }}</button>
          <button type="button" class="underline hover:text-forest" data-test="message-delete" @click="emit('remove')">{{ t('delete') }}</button>
        </template>
      </span>
      <!-- a message of the other person can be reported even in a blocked dialogue (SRS 3.2.21) -->
      <span
        v-if="!message.mine && !message.deleted && !message.sending && !message.failed"
        class="xl:opacity-0 xl:group-hover:opacity-100 xl:group-focus-within:opacity-100 transition-opacity"
      >
        <ReportButton target-type="Message" :target-id="message.id" compact inherit />
      </span>
    </div>
  </li>
</template>

<script setup lang="ts">
// Imports
import type { ChatMessageView } from '~/types/chat';
import { chatTime, REACTIONS } from '~/utils/chat';

// Props
const props = withDefaults(defineProps<{ message: ChatMessageView; locked?: boolean }>(), { locked: false });

// Emits
const emit = defineEmits<{ react: [type: string, mine: boolean]; reply: []; edit: []; remove: []; retry: []; join: [callId: string] }>();

// Utils
const { t, locale } = useI18n();

// Computed
const onlyAttachments = computed(() => !props.message.deleted && !props.message.text && !props.message.quoted && props.message.attachments.length > 0);

// Methods
function isMine(type: string): boolean {
  return props.message.reactions.some((reaction) => reaction.type === type && reaction.mine);
}
</script>
