<template>
  <section class="bg-almost-white rounded-3xl border border-red-200 p-5 md:p-6" data-test="account-deletion-section">
    <div class="flex flex-col lg:flex-row lg:items-start lg:justify-between gap-4">
      <div class="min-w-0">
        <h2 class="font-kharkiv text-h5 xl:text-h4 text-red-800">{{ t('account_deletion.title') }}</h2>
        <p class="mt-2 text-sm text-charcoal leading-relaxed">{{ t('account_deletion.description') }}</p>
        <p class="mt-1.5 text-sm text-sage leading-relaxed">{{ t('account_deletion.hold_hint') }}</p>
      </div>
      <AppButton
        v-if="!status?.blockedByLastAdmin && !status?.deletionRequestedAt"
        variant="danger"
        block
        class="md:w-auto max-w-full shrink-0"
        data-test="account-delete-open"
        @click="openDialog"
      >
        <AppIcon name="trash" />{{ t('account_deletion.button') }}
      </AppButton>
    </div>

    <p
      v-if="status?.blockedByLastAdmin"
      class="mt-4 border-l-4 border-sage bg-sand rounded-r-lg px-4 py-3 text-sm"
      role="status"
      data-test="account-delete-last-admin"
    >
      {{ t('account_deletion.last_admin_blocked') }}
    </p>

    <div
      v-else-if="status?.deletionRequestedAt"
      class="mt-4 rounded-2xl border-l-4 border-radar bg-sand/70 p-4"
      role="status"
      data-test="account-deletion-hold-banner"
    >
      <p class="font-montserratMedium text-base text-charcoal">{{ t('account_deletion.hold_active_title') }}</p>
      <p class="mt-1 text-sm text-sage">{{ t('account_deletion.hold_active_since', { date: formatDate(status.deletionRequestedAt, locale) }) }}</p>
      <ul v-if="hasHolds" class="mt-2.5 list-disc list-inside text-sm text-charcoal space-y-1">
        <li v-if="status.holds.activeAssignments > 0">
          {{ t('account_deletion.hold_assignments', { count: status.holds.activeAssignments }) }}
        </li>
        <li v-if="status.holds.openComplaints > 0">
          {{ t('account_deletion.hold_complaints', { count: status.holds.openComplaints }) }}
        </li>
      </ul>
      <div class="mt-4">
        <AppButton
          variant="secondary"
          size="sm"
          block
          :loading="cancelling"
          class="md:w-auto max-w-full"
          data-test="account-deletion-cancel"
          @click="cancelPending"
        >
          {{ t('account_deletion.cancel_request') }}
        </AppButton>
      </div>
    </div>

    <div v-else-if="hasHolds" class="mt-4 rounded-2xl border border-sand-dark bg-sand/40 p-4 text-sm" data-test="account-deletion-hold-preview">
      <p class="font-montserratMedium text-charcoal">{{ t('account_deletion.hold_preview_title') }}</p>
      <ul class="mt-1.5 list-disc list-inside text-sage space-y-1">
        <li v-if="status!.holds.activeAssignments > 0">
          {{ t('account_deletion.hold_assignments', { count: status!.holds.activeAssignments }) }}
        </li>
        <li v-if="status!.holds.openComplaints > 0">
          {{ t('account_deletion.hold_complaints', { count: status!.holds.openComplaints }) }}
        </li>
      </ul>
    </div>

    <Teleport to="body">
      <div v-if="dialogOpen" class="fixed inset-0 z-50 flex items-center justify-center p-4" @keydown.esc="closeDialog">
        <div class="fixed inset-0 bg-charcoal/60" @click="closeDialog" />
        <form
          role="dialog"
          aria-modal="true"
          :aria-labelledby="titleId"
          class="relative w-full max-w-xl max-h-[calc(100dvh-2rem)] overflow-y-auto bg-almost-white rounded-3xl border-2 border-red-700 p-6 md:p-8 shadow-lg"
          novalidate
          data-test="account-delete-modal"
          @submit.prevent="submit"
        >
          <h3 :id="titleId" class="font-kharkiv text-h5 text-red-800 mb-3">{{ t('account_deletion.modal_title') }}</h3>
          <p class="text-sm leading-relaxed text-charcoal mb-4">
            {{ t(hasHolds ? 'account_deletion.modal_hold_warning' : 'account_deletion.modal_warning') }}
          </p>

          <ul v-if="hasHolds" class="mb-4 rounded-2xl bg-sand/60 p-3.5 list-disc list-inside text-sm text-charcoal space-y-1">
            <li v-if="status!.holds.activeAssignments > 0">
              {{ t('account_deletion.hold_assignments', { count: status!.holds.activeAssignments }) }}
            </li>
            <li v-if="status!.holds.openComplaints > 0">
              {{ t('account_deletion.hold_complaints', { count: status!.holds.openComplaints }) }}
            </li>
          </ul>

          <label :for="passwordId" class="block font-montserratMedium text-sm mb-2">{{ t('account_deletion.password_label') }}*</label>
          <div class="relative">
            <input
              :id="passwordId"
              ref="passwordInput"
              v-model="password"
              :type="showPassword ? 'text' : 'password'"
              autocomplete="current-password"
              :placeholder="t('account_deletion.password_placeholder')"
              class="w-full p-3 pr-11 border-2 rounded-lg outline-none bg-almost-white focus:border-forest"
              :class="error ? 'border-radar' : 'border-sage'"
              :aria-invalid="!!error"
              :aria-describedby="`${passwordId}-error`"
              data-test="account-delete-password"
            />
            <button
              type="button"
              class="absolute right-3 top-1/2 -translate-y-1/2 text-sage hover:text-charcoal"
              :aria-label="t(showPassword ? 'hide_password' : 'show_password')"
              @click="showPassword = !showPassword"
            >
              <AppIcon :name="showPassword ? 'eye-off' : 'eye'" class="h-5 w-5" />
            </button>
          </div>
          <FieldError :id="`${passwordId}-error`" :text="error" />

          <div class="flex flex-col-reverse md:flex-row md:flex-wrap md:justify-end gap-3 mt-6">
            <AppButton variant="secondary" block class="md:w-auto max-w-full" :disabled="submitting" @click="closeDialog">{{ t('cancel') }}</AppButton>
            <AppButton type="submit" variant="danger" block class="md:w-auto max-w-full" :loading="submitting" data-test="account-delete-confirm">
              {{ t(hasHolds ? 'account_deletion.confirm_hold_button' : 'account_deletion.confirm_button') }}
            </AppButton>
          </div>
        </form>
      </div>
    </Teleport>
  </section>
</template>

<script setup lang="ts">
// Imports
import type { AccountDeletionStatus } from '~/types/profile';

// Composables
const profileApi = useProfile();
const { sessionEnded } = useAuth();
const { show } = useFlash();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
const titleId = useId();
const passwordId = useId();

// Data
const status = ref<AccountDeletionStatus | null>(null);
const dialogOpen = ref(false);
const password = ref('');
const showPassword = ref(false);
const error = ref('');
const submitting = ref(false);
const cancelling = ref(false);
const passwordInput = ref<HTMLInputElement | null>(null);

// Computed
const hasHolds = computed(() => (status.value?.holds.activeAssignments ?? 0) > 0 || (status.value?.holds.openComplaints ?? 0) > 0);

// Methods
async function loadStatus() {
  try {
    status.value = await profileApi.deletionStatus();
  } catch {
    // Non-blocking: the modal still enforces server-side checks on submit.
  }
}

async function openDialog() {
  password.value = '';
  showPassword.value = false;
  error.value = '';
  dialogOpen.value = true;
  void loadStatus();
  await nextTick();
  passwordInput.value?.focus();
}

function closeDialog() {
  if (submitting.value) return;
  dialogOpen.value = false;
}

async function submit() {
  if (!password.value.trim()) {
    error.value = t('errors.PASSWORD_REQUIRED');
    passwordInput.value?.focus();
    return;
  }
  submitting.value = true;
  error.value = '';
  try {
    const result = await profileApi.deleteAccount(password.value);
    if (result.status === 'deleted') {
      dialogOpen.value = false;
      sessionEnded();
      show(t('account_deletion.deleted'));
      await navigateTo('/main');
      return;
    }
    status.value = {
      deletionRequestedAt: result.deletionRequestedAt,
      holds: result.holds,
      blockedByLastAdmin: false,
    };
    dialogOpen.value = false;
    show(t('account_deletion.on_hold_flash'));
  } catch (failure) {
    const apiError = toApiError(failure);
    if (apiError.status === 401) {
      dialogOpen.value = false;
      sessionEnded();
      await navigateTo('/login');
      return;
    }
    error.value = errorText(apiError, 'errors.SERVER_ERROR');
    passwordInput.value?.focus();
  } finally {
    submitting.value = false;
  }
}

async function cancelPending() {
  cancelling.value = true;
  try {
    await profileApi.cancelDeletion();
    if (status.value) status.value.deletionRequestedAt = null;
    show(t('account_deletion.cancelled_flash'));
    await loadStatus();
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SERVER_ERROR'), 'alert');
  } finally {
    cancelling.value = false;
  }
}

// Lifecycle
onMounted(loadStatus);
</script>
