<template>
  <div v-if="open" class="fixed inset-0 z-50 flex items-center justify-center p-4" @keydown.esc="emit('close')">
    <div class="fixed inset-0 bg-charcoal opacity-60" @click="emit('close')" />
    <form
      role="dialog"
      aria-modal="true"
      :aria-labelledby="titleId"
      class="relative w-full max-w-lg bg-almost-white rounded-3xl border-2 border-forest p-6 md:p-8 shadow-lg"
      novalidate
      @submit.prevent="submit"
    >
      <h2 :id="titleId" class="font-kharkiv text-h5 mb-3">{{ title }}</h2>
      <p v-if="message" class="text-sm leading-relaxed mb-4">{{ message }}</p>
      <slot />
      <template v-if="askReason">
        <label :for="fieldId" class="block font-montserratMedium mb-2"
          >{{ t('admin.reason') }}<span v-if="reasonRequired">*</span>
          <span v-else class="text-sage text-sm font-montserratRegular">({{ t('optional') }})</span></label
        >
        <textarea
          :id="fieldId"
          ref="field"
          v-model="reason"
          rows="3"
          maxlength="500"
          class="w-full p-3 border-2 rounded-lg outline-none bg-almost-white resize-none focus:border-forest"
          :class="error ? 'border-radar' : 'border-sage'"
          :aria-invalid="!!error"
          :aria-describedby="`${fieldId}-error`"
          data-test="reason-input"
        />
        <div class="flex justify-between gap-3">
          <FieldError :id="`${fieldId}-error`" :text="error" />
          <span class="text-xs text-sage mt-1 ml-auto">{{ reason.length }}/500</span>
        </div>
      </template>
      <div class="flex flex-col-reverse sm:flex-row sm:justify-end gap-3 mt-6">
        <AppButton variant="secondary" @click="emit('close')">{{ t('cancel') }}</AppButton>
        <AppButton type="submit" :variant="danger ? 'danger' : 'primary'" :loading="busy" data-test="reason-confirm">{{ confirmLabel }}</AppButton>
      </div>
    </form>
  </div>
</template>

<script setup lang="ts">
// Props
const props = withDefaults(
  defineProps<{
    open: boolean;
    title: string;
    message?: string;
    confirmLabel: string;
    danger?: boolean;
    askReason?: boolean;
    reasonRequired?: boolean;
    busy?: boolean;
  }>(),
  { message: '', danger: false, askReason: true, reasonRequired: true, busy: false }
);

// Emits
const emit = defineEmits<{ confirm: [reason: string]; close: [] }>();

// Utils
const { t } = useI18n();
const titleId = useId();
const fieldId = useId();

// Data
const reason = ref('');
const error = ref('');
const field = ref<HTMLTextAreaElement | null>(null);

// Methods
function submit() {
  const text = reason.value.trim();
  // SRS 3.6 item 10: no hiding, blocking or deleting without a reason
  if (props.askReason && (props.reasonRequired || text) && (text.length < 3 || text.length > 500)) {
    error.value = t('errors.REASON_REQUIRED');
    field.value?.focus();
    return;
  }
  emit('confirm', text);
}

// Watchers
watch(
  () => props.open,
  async (open) => {
    if (!open) return;
    reason.value = '';
    error.value = '';
    await nextTick();
    field.value?.focus();
  }
);
</script>
