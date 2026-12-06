<template>
  <div class="max-w-lg mx-auto my-[4vh]">
    <div class="bg-almost-white rounded-3xl p-6 md:p-10 shadow-sm">
      <div class="flex items-center gap-3 mb-6">
        <span class="h-12 w-12 rounded-full bg-forest text-almost-white flex items-center justify-center shrink-0"
          ><AppIcon name="lock" class="h-6 w-6"
        /></span>
        <div>
          <p class="text-xs uppercase tracking-widest text-sage">{{ t('admin.title') }}</p>
          <h1 class="font-kharkiv text-h5 md:text-h4 leading-tight">{{ t(status && !status.enabled ? 'admin.verify.setup_title' : 'admin.verify.title') }}</h1>
        </div>
      </div>

      <LoadingSpinner v-if="loading" />

      <template v-else>
        <!-- first entry: connect an authenticator app (Google Authenticator, Authy, 1Password ...) -->
        <div v-if="status && !status.enabled" class="mb-6" data-test="2fa-setup">
          <ol class="list-decimal pl-5 space-y-2 text-sm leading-relaxed mb-5">
            <li>{{ t('admin.verify.step_install') }}</li>
            <li>{{ t('admin.verify.step_scan') }}</li>
            <li>{{ t('admin.verify.step_code') }}</li>
          </ol>
          <AppButton v-if="!setup" block :loading="busy" data-test="2fa-start" @click="startSetup">{{ t('admin.verify.start') }}</AppButton>
          <div v-else class="flex flex-col sm:flex-row items-center gap-5 rounded-2xl bg-sand/40 p-4">
            <!-- eslint-disable-next-line vue/no-v-html -- the SVG is generated locally from the otpauth link -->
            <div class="w-44 h-44 shrink-0 bg-almost-white rounded-xl p-2" role="img" :aria-label="t('admin.verify.qr')" v-html="qrSvg" />
            <div class="min-w-0 text-sm">
              <p class="text-sage mb-1">{{ t('admin.verify.manual') }}</p>
              <p class="font-mono text-base break-all tracking-wider select-all" data-test="2fa-secret">{{ groupedSecret }}</p>
            </div>
          </div>
        </div>
        <p v-else class="text-sm text-sage leading-relaxed mb-6">{{ t('admin.verify.hint') }}</p>

        <form v-if="status?.enabled || setup" novalidate @submit.prevent="verify">
          <label for="admin-code" class="block font-montserratMedium mb-2">{{ t('admin.verify.code') }}</label>
          <input
            id="admin-code"
            ref="input"
            v-model="code"
            inputmode="numeric"
            autocomplete="one-time-code"
            maxlength="6"
            placeholder="••••••"
            class="w-full h-14 text-center text-2xl tracking-[0.5em] font-montserratMedium border-2 rounded-xl bg-almost-white outline-none focus:border-forest"
            :class="error ? 'border-radar' : 'border-sage'"
            :aria-invalid="!!error"
            aria-describedby="admin-code-error"
            data-test="2fa-code"
            @input="code = code.replace(/\D/g, '').slice(0, 6)"
          />
          <FieldError id="admin-code-error" :text="error" />
          <AppButton type="submit" size="lg" block class="mt-5" :loading="busy" :disabled="code.length !== 6" data-test="2fa-submit">{{
            t('admin.verify.submit')
          }}</AppButton>
        </form>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import { renderSVG } from 'uqr';
import type { TwoFactorStatus } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const verified = useAdminVerified();

// Utils
const { t } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.verify.title')} - HelpRadar`) });

// Data
const status = ref<TwoFactorStatus | null>(null);
const setup = ref<{ secret: string; otpauthUrl: string } | null>(null);
const code = ref('');
const error = ref('');
const busy = ref(false);
const loading = ref(true);
const input = ref<HTMLInputElement | null>(null);

// Computed
const qrSvg = computed(() => (setup.value ? renderSVG(setup.value.otpauthUrl, { border: 1 }) : ''));
const groupedSecret = computed(() => setup.value?.secret.match(/.{1,4}/g)?.join(' ') ?? '');
const redirect = computed(() => {
  const target = typeof route.query.redirect === 'string' ? route.query.redirect : '';
  return target.startsWith('/admin') && !target.startsWith('/admin/verify') ? target : '/admin';
});

// Methods
async function startSetup() {
  busy.value = true;
  error.value = '';
  try {
    setup.value = await admin.setupTwoFactor();
    await nextTick();
    input.value?.focus();
  } catch (failure) {
    error.value = errorText(toApiError(failure));
  } finally {
    busy.value = false;
  }
}

async function verify() {
  if (code.value.length !== 6 || busy.value) return;
  busy.value = true;
  error.value = '';
  try {
    await admin.verifyTwoFactor(code.value);
    verified.value = true;
    await navigateTo(redirect.value);
  } catch (failure) {
    const apiError = toApiError(failure);
    error.value =
      apiError.code === 'ADMIN_2FA_LOCKED'
        ? t('admin.verify.locked', { minutes: Math.max(1, Math.ceil(Number(apiError.data.retryAfterSeconds ?? 900) / 60)) })
        : errorText(apiError);
    code.value = '';
    input.value?.focus();
  } finally {
    busy.value = false;
  }
}

// Lifecycle
onMounted(async () => {
  try {
    status.value = await admin.twoFactorStatus();
    if (status.value.verified) {
      verified.value = true;
      await navigateTo(redirect.value);
      return;
    }
  } catch (failure) {
    error.value = errorText(toApiError(failure));
  } finally {
    loading.value = false;
  }
  await nextTick();
  input.value?.focus();
});
</script>
