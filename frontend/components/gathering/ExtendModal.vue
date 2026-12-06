<template>
  <div v-if="isOpen" class="fixed inset-0 flex items-center justify-center z-50" @keydown.esc="emit('close')">
    <div class="fixed inset-0 bg-charcoal opacity-60" @click="emit('close')" />
    <div
      ref="dialog"
      role="dialog"
      aria-modal="true"
      aria-labelledby="gathering-extend-title"
      aria-describedby="gathering-extend-message"
      class="bg-almost-white rounded-3xl border-2 border-forest p-8 shadow-lg z-60 relative xl:w-[30%] md:w-[70%] sm:w-[95%]"
      data-test="gathering-extend-dialog"
    >
      <h2 id="gathering-extend-title" class="xl:text-relative-h4 md:text-relative-h2 sm:text-relative-h1 font-kharkiv mb-4 text-center">
        {{ t('gathering.extend_title') }}
      </h2>
      <p id="gathering-extend-message" class="text-center mb-5">{{ t('gathering.extend_message') }}</p>
      <div class="flex justify-center mb-3">
        <AppSelect
          v-model="days"
          :options="options"
          :prefix="t('gathering.extend_days')"
          :label="t('gathering.extend_days')"
          data-test="gathering-extend-days"
        />
      </div>
      <p class="text-center text-sm text-sage mb-6" aria-live="polite" data-test="gathering-extend-until">
        {{ t('gathering.extend_until', { date: formatDate(until, locale) }) }}
      </p>
      <div class="flex flex-wrap justify-center gap-4">
        <AppButton class="min-w-[7rem]" :loading="busy" data-test="gathering-extend-confirm" @click="emit('confirm', days)">{{
          t('gathering.extend')
        }}</AppButton>
        <AppButton variant="secondary" class="min-w-[7rem]" @click="emit('close')">{{ t('cancel') }}</AppButton>
      </div>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import { LIMITS } from '~/utils/validation';

// Props
const props = defineProps<{ isOpen: boolean; expiresAt: string; busy?: boolean }>();

// Emits
const emit = defineEmits<{ confirm: [days: number]; close: [] }>();

// Utils
const { t, locale } = useI18n();

// Constants
const DAY_MS = 24 * 60 * 60 * 1000;
const options = Array.from({ length: LIMITS.gatheringExtendMax }, (_, index) => ({ value: index + 1, label: String(index + 1) }));

// Data
const dialog = ref<HTMLElement | null>(null);
const days = ref(7);

// Computed
const until = computed(() => new Date(new Date(props.expiresAt).getTime() + days.value * DAY_MS).toISOString());

// Watchers
watch(
  () => props.isOpen,
  async (open) => {
    if (!open) return;
    days.value = 7;
    await nextTick();
    dialog.value?.querySelector<HTMLElement>('button, input')?.focus();
  }
);
</script>
