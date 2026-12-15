<template>
  <!-- one column of equal-width buttons; the parent decides how wide the column is -->
  <div class="flex flex-col gap-3">
    <template v-if="gathering.isOwner && manage">
      <template v-if="gathering.status === 'Active'">
        <AppButton v-if="detailed" :to="`/gatherings/${gathering.id}/edit`" variant="secondary" block data-test="gathering-edit">
          <AppIcon name="pencil" class="h-4 w-4" />{{ t('edit') }}
        </AppButton>
        <AppButton variant="secondary" block :disabled="busy" data-test="gathering-urgent" @click="toggleUrgent">
          <AppIcon name="alert" class="h-4 w-4" />{{ t(gathering.isUrgent ? 'gathering.remove_urgent' : 'gathering.make_urgent') }}
        </AppButton>
        <AppButton v-if="!ended" variant="secondary" block :disabled="busy" data-test="gathering-extend" @click="extending = true">
          <AppIcon name="calendar" class="h-4 w-4" />{{ t('gathering.extend') }}
        </AppButton>
        <AppButton variant="secondary" block :disabled="busy" data-test="gathering-close" @click="confirming = 'close'">
          <AppIcon name="check-circle" class="h-4 w-4" />{{ t('gathering.close') }}
        </AppButton>
        <AppButton variant="danger" block :disabled="busy" data-test="gathering-delete" @click="confirming = 'delete'">
          <AppIcon name="trash" class="h-4 w-4" />{{ t('delete') }}
        </AppButton>
      </template>
      <template v-else>
        <AppButton :to="`/gatherings/${gathering.id}#report`" variant="secondary" block data-test="gathering-report">{{
          t(gathering.report ? 'gathering.view_report' : 'gathering.add_report')
        }}</AppButton>
        <AppButton v-if="detailed" variant="danger" block :disabled="busy" data-test="gathering-delete" @click="confirming = 'delete'">
          <AppIcon name="trash" class="h-4 w-4" />{{ t('delete') }}
        </AppButton>
      </template>
    </template>
    <template v-else>
      <!-- with card payments on, donations go through the form on the details page ("More details" on the card), so there is no extra button -->
      <AppButton
        v-if="gathering.status === 'Active' && !gathering.cardPaymentsEnabled"
        :href="gathering.jarUrl"
        target="_blank"
        rel="noopener noreferrer"
        block
        data-test="gathering-support"
        ><AppIcon name="wallet" class="h-4 w-4" />{{ t('gathering.support') }}</AppButton
      >
      <!-- the report link only makes sense once the author has written one -->
      <AppButton
        v-else-if="gathering.status === 'Closed' && gathering.report"
        :to="`/gatherings/${gathering.id}#report`"
        variant="secondary"
        block
        data-test="gathering-report"
        >{{ t('gathering.view_report') }}</AppButton
      >
      <AppButton v-if="!gathering.isOwner" variant="secondary" block :disabled="busy" data-test="gathering-ask" @click="ask">
        <AppIcon name="chat" class="h-4 w-4" />{{ t('gathering.ask') }}
      </AppButton>
    </template>
    <ModalAsk
      :is-open="confirming !== null"
      :title="t(confirming === 'delete' ? 'gathering.delete' : 'gathering.close')"
      :message="t(confirming === 'delete' ? 'gathering.delete_confirm' : 'gathering.close_confirm')"
      @confirm="confirmed"
      @close="confirming = null"
    />
    <GatheringExtendModal :is-open="extending" :expires-at="gathering.expiresAt" :busy="busy" @confirm="extend" @close="extending = false" />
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
const { t, locale } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();

// Data
const busy = ref(false);
const confirming = ref<'close' | 'delete' | null>(null);
const extending = ref(false);

// Computed
/** The period is over: the gathering waits for the automatic closing and cannot be extended. */
const ended = computed(() => new Date(props.gathering.expiresAt).getTime() <= Date.now());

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

function extend(days: number) {
  return run(async () => {
    const updated = await gatherings.extend(props.gathering.id, days);
    extending.value = false;
    emit('updated', updated);
    show(t('gathering.extended', { date: formatDate(updated.expiresAt, locale.value) }));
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
