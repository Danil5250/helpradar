<template>
  <section class="bg-almost-white rounded-3xl p-5 md:p-6" data-test="notification-settings-section">
    <h2 class="font-kharkiv text-h5 xl:text-h4 mb-4">{{ t('notifications.settings_title') }}</h2>
    <label class="block cursor-pointer select-none">
      <div class="flex items-center justify-between gap-4">
        <p class="font-montserratMedium text-base text-charcoal min-w-0">{{ t('notifications.email_toggle_label') }}</p>
        <span class="relative inline-flex h-7 w-12 shrink-0 items-center">
          <input
            type="checkbox"
            class="peer sr-only"
            :checked="enabled"
            :disabled="saving"
            data-test="email-notifications-toggle"
            @change="toggle(($event.target as HTMLInputElement).checked)"
          />
          <span
            class="h-7 w-12 rounded-full border-2 border-sage bg-sand transition peer-checked:border-forest peer-checked:bg-forest peer-focus-visible:ring-2 peer-focus-visible:ring-olive/60 peer-disabled:opacity-60"
          />
          <span class="absolute left-1 h-5 w-5 rounded-full bg-almost-white shadow transition-transform peer-checked:translate-x-5" />
        </span>
      </div>
      <p class="mt-2 text-sm text-sage leading-relaxed">{{ t('notifications.email_toggle_hint') }}</p>
    </label>
  </section>
</template>

<script setup lang="ts">
// Props
const props = defineProps<{ enabled: boolean }>();

// Emits
const emit = defineEmits<{ updated: [enabled: boolean] }>();

// Composables
const profileApi = useProfile();
const { show } = useFlash();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();

// Data
const saving = ref(false);

// Methods
async function toggle(next: boolean) {
  if (saving.value || next === props.enabled) return;
  saving.value = true;
  try {
    await profileApi.update({ emailNotificationsEnabled: next });
    emit('updated', next);
    show(t('notifications.settings_saved'));
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  } finally {
    saving.value = false;
  }
}
</script>
