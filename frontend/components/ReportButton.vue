<template>
  <!-- administrators decide on complaints instead of sending them -->
  <button
    v-if="compact && !isAdmin"
    type="button"
    class="inline-flex items-center gap-1 text-xs hover:text-red-800 underline"
    :class="inherit ? '' : 'text-sage'"
    :data-test="`report-${targetType}`"
    @click="start"
  >
    <AppIcon name="flag" class="h-3.5 w-3.5" />{{ t('report.button') }}
  </button>
  <AppButton v-else-if="!isAdmin" variant="secondary" :block="block" :data-test="`report-${targetType}`" @click="start"
    ><AppIcon name="flag" />{{ t('report.button') }}</AppButton
  >

  <Teleport to="body">
    <div v-if="open" class="fixed inset-0 z-50 flex items-center justify-center p-4" @keydown.esc="open = false">
      <div class="fixed inset-0 bg-charcoal opacity-60" @click="open = false" />
      <form
        role="dialog"
        aria-modal="true"
        :aria-labelledby="titleId"
        class="relative w-full max-w-lg max-h-[calc(100dvh-2rem)] overflow-y-auto bg-almost-white rounded-3xl border-2 border-forest p-6 md:p-8 shadow-lg"
        novalidate
        @submit.prevent="send"
      >
        <h2 :id="titleId" class="font-kharkiv text-h5 mb-2">{{ t('report.title') }}</h2>
        <p class="text-sm text-sage mb-4">{{ t('report.hint') }}</p>
        <fieldset class="mb-4">
          <legend class="font-montserratMedium mb-2">{{ t('report.reason') }}*</legend>
          <div class="flex flex-col gap-2">
            <label
              v-for="code in COMPLAINT_REASONS"
              :key="code"
              class="flex items-center gap-3 rounded-xl border-2 px-4 py-2.5 cursor-pointer transition has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-olive/60"
              :class="reason === code ? 'border-forest bg-olive/10' : 'border-sand hover:border-olive'"
            >
              <input v-model="reason" type="radio" name="report-reason" :value="code" class="accent-forest h-4 w-4" />{{ t(`report.reasons.${code}`) }}
            </label>
          </div>
          <FieldError :text="reasonError" />
        </fieldset>
        <label :for="commentId" class="block font-montserratMedium mb-2"
          >{{ t('report.comment') }} <span class="text-sage text-sm font-montserratRegular">({{ t('optional') }})</span></label
        >
        <textarea
          :id="commentId"
          v-model="comment"
          rows="3"
          maxlength="500"
          class="w-full p-3 border-2 border-sage rounded-lg outline-none resize-none focus:border-forest"
        />
        <p class="text-xs text-sage text-right">{{ comment.length }}/500</p>
        <p v-if="error" class="mt-2 text-sm border-l-4 border-radar pl-3" role="alert">{{ error }}</p>
        <div class="flex flex-col-reverse sm:flex-row sm:justify-end gap-3 mt-5">
          <AppButton variant="secondary" @click="open = false">{{ t('cancel') }}</AppButton>
          <AppButton type="submit" :loading="busy" data-test="report-send">{{ t('report.send') }}</AppButton>
        </div>
      </form>
    </div>
  </Teleport>
</template>

<script setup lang="ts">
// Imports
import { COMPLAINT_REASONS, type ComplaintReason } from '~/types/admin';

// Props
const props = withDefaults(
  defineProps<{
    targetType: 'Announcement' | 'Gathering' | 'User' | 'Comment' | 'Message';
    /** For chat messages: the id of the message in the chat service. */
    targetId: number | string;
    compact?: boolean;
    block?: boolean;
    /** Takes the text colour of the surrounding line (chat message actions). */
    inherit?: boolean;
  }>(),
  {
    compact: false,
    block: false,
    inherit: false,
  }
);

// Composables
const { isAuthenticated, role } = useAuth();
const isAdmin = computed(() => role.value === 'administrator');
const { show } = useFlash();

// Utils
const { t } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();
const titleId = useId();
const commentId = useId();

// Data
const open = ref(false);
const reason = ref<ComplaintReason | ''>('');
const comment = ref('');
const reasonError = ref('');
const error = ref('');
const busy = ref(false);

// Methods
/** SRS 3.6 item 7: only signed-in users report; guests go to the login first. */
async function start() {
  if (!isAuthenticated.value) {
    await navigateTo({ path: '/login', query: { redirect: route.fullPath } });
    return;
  }
  reason.value = '';
  comment.value = '';
  reasonError.value = '';
  error.value = '';
  open.value = true;
}

async function send() {
  if (!reason.value) {
    reasonError.value = t('errors.COMPLAINT_REASON_REQUIRED');
    return;
  }
  busy.value = true;
  error.value = '';
  try {
    const details = { reason: reason.value, ...(comment.value.trim() ? { comment: comment.value.trim() } : {}) };
    // chat messages live in the chat service and are known by their own id there
    await apiFetch(props.targetType === 'Message' ? '/complaints/message' : '/complaints', {
      method: 'POST',
      body: props.targetType === 'Message' ? { messageId: props.targetId, ...details } : { targetType: props.targetType, targetId: props.targetId, ...details },
    });
    open.value = false;
    show(t('report.sent'));
  } catch (failure) {
    const apiError = toApiError(failure);
    if (apiError.code === 'COMPLAINT_DUPLICATE') {
      open.value = false;
      show(errorText(apiError), 'info');
    } else error.value = errorText(apiError, 'errors.SAVE_FAILED');
  } finally {
    busy.value = false;
  }
}
</script>
