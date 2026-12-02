<template>
  <div class="flex flex-wrap justify-center gap-3">
    <template v-if="gathering.isOwner && manage">
      <template v-if="gathering.status === 'Active'">
        <a
          :href="gathering.jarUrl"
          target="_blank"
          rel="noopener noreferrer"
          :class="[buttonClass, 'border-forest text-forest']"
          data-test="gathering-to-jar"
          >{{ t('gathering.to_jar') }}</a
        >
        <button type="button" :class="[buttonClass, 'border-radar text-charcoal']" :disabled="busy" data-test="gathering-urgent" @click="toggleUrgent">
          {{ t(gathering.isUrgent ? 'gathering.remove_urgent' : 'gathering.make_urgent') }}
        </button>
        <NuxtLink v-if="detailed" :to="`/gatherings/${gathering.id}/edit`" :class="[buttonClass, 'border-forest text-forest']" data-test="gathering-edit">{{
          t('edit')
        }}</NuxtLink>
        <button
          type="button"
          :class="[buttonClass, 'border-red-700 text-red-700']"
          :disabled="busy"
          data-test="gathering-delete"
          @click="confirming = 'delete'"
        >
          <AppIcon name="trash" class="h-4 w-4" />{{ t('delete') }}
        </button>
        <button type="button" :class="[buttonClass, 'border-forest text-forest']" :disabled="busy" data-test="gathering-close" @click="confirming = 'close'">
          <AppIcon name="check-circle" class="h-4 w-4" />{{ t('gathering.close') }}
        </button>
      </template>
      <template v-else>
        <NuxtLink :to="`/gatherings/${gathering.id}#report`" :class="[buttonClass, 'border-forest text-forest']" data-test="gathering-report">{{
          t(gathering.report ? 'gathering.view_report' : 'gathering.add_report')
        }}</NuxtLink>
        <button
          v-if="detailed"
          type="button"
          :class="[buttonClass, 'border-red-700 text-red-700']"
          :disabled="busy"
          data-test="gathering-delete"
          @click="confirming = 'delete'"
        >
          <AppIcon name="trash" class="h-4 w-4" />{{ t('delete') }}
        </button>
      </template>
    </template>
    <template v-else>
      <NuxtLink
        v-if="gathering.cardPaymentsEnabled && !detailed"
        :to="`/gatherings/${gathering.id}#donate`"
        :class="[buttonClass, 'border-radar bg-radar font-bold text-charcoal']"
        data-test="gathering-support"
        ><AppIcon name="wallet" class="h-5 w-5" />{{ t('gathering.support') }}</NuxtLink
      >
      <a
        v-else-if="gathering.status === 'Active'"
        :href="gathering.jarUrl"
        target="_blank"
        rel="noopener noreferrer"
        :class="[buttonClass, 'border-radar bg-radar font-bold text-charcoal']"
        data-test="gathering-support"
        ><AppIcon name="wallet" class="h-5 w-5" />{{ t(gathering.cardPaymentsEnabled ? 'gathering.to_jar' : 'gathering.support') }}</a
      >
      <NuxtLink v-else :to="`/gatherings/${gathering.id}#report`" :class="[buttonClass, 'border-radar text-charcoal']" data-test="gathering-report">{{
        t('gathering.view_report')
      }}</NuxtLink>
      <button
        v-if="!gathering.isOwner"
        type="button"
        :class="[buttonClass, 'border-forest text-charcoal']"
        :disabled="busy"
        data-test="gathering-ask"
        @click="ask"
      >
        <AppIcon name="chat" class="h-5 w-5" />{{ t('gathering.ask') }}
      </button>
    </template>
    <ModalAsk
      :is-open="confirming !== null"
      :title="t(confirming === 'delete' ? 'gathering.delete' : 'gathering.close')"
      :message="t(confirming === 'delete' ? 'gathering.delete_confirm' : 'gathering.close_confirm')"
      @confirm="confirmed"
      @close="confirming = null"
    />
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Gathering } from '~/types/gathering';

// Props
const props = withDefaults(defineProps<{ gathering: Gathering; manage?: boolean; detailed?: boolean }>(), { manage: false, detailed: false });

// Emits
const emit = defineEmits<{ updated: [gathering: Gathering]; deleted: [] }>();

// Composables
const { isAuthenticated, sessionEnded } = useAuth();
const { show } = useFlash();
const gatherings = useGatherings();
const chat = useChat();

// Utils
const { t } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();

// Data
const busy = ref(false);
const confirming = ref<'close' | 'delete' | null>(null);

// Constants
const buttonClass =
  'inline-flex items-center justify-center gap-2 rounded-full border-2 px-4 py-2 text-sm uppercase font-montserratMedium transition hover:ring-2 hover:ring-olive/40 disabled:opacity-60';

// Methods
async function run(action: () => Promise<void>) {
  if (busy.value) return;
  busy.value = true;
  try {
    await action();
  } catch (error) {
    const apiError = toApiError(error);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo({ path: '/login', query: { redirect: route.fullPath } });
      return;
    }
    show(errorText(apiError, apiError.code === 'CHAT_UNAVAILABLE' ? 'errors.CHAT_UNAVAILABLE' : 'errors.SAVE_FAILED'), 'alert');
  } finally {
    busy.value = false;
  }
}

function toggleUrgent() {
  return run(async () => {
    emit('updated', await gatherings.update(props.gathering.id, { isUrgent: !props.gathering.isUrgent }));
    show(t('changes_saved'));
  });
}

async function ask() {
  if (!isAuthenticated.value) {
    await navigateTo({ path: '/login', query: { redirect: route.fullPath } });
    return;
  }
  await run(async () => {
    const channel = await chat.askAuthor(props.gathering.id, props.gathering.author.id);
    await navigateTo({ path: '/chat', query: { channel } });
  });
}

async function confirmed() {
  const action = confirming.value;
  confirming.value = null;
  await run(async () => {
    if (action === 'close') {
      emit('updated', await gatherings.close(props.gathering.id));
      show(t('gathering.closed_message'));
    } else if (action === 'delete') {
      await gatherings.remove(props.gathering.id);
      show(t('gathering.deleted'));
      emit('deleted');
    }
  });
}
</script>
