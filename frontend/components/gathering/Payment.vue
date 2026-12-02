<template>
  <section v-if="gathering.cardPaymentsEnabled || sessionId || canceled" id="donate" class="mt-6 border-t border-sand pt-5">
    <template v-if="sessionId">
      <p role="status">{{ t(`gathering.payment_${receipt}`) }}</p>
      <button v-if="receipt === 'pending' || receipt === 'unknown'" type="button" class="mt-2 underline text-forest" @click="refresh++">
        {{ t('gathering.check_payment') }}
      </button>
    </template>
    <p v-else-if="canceled" role="status" class="mb-3">{{ t('gathering.payment_canceled') }}</p>
    <form v-if="gathering.cardPaymentsEnabled && (!sessionId || receipt === 'failed')" @submit.prevent="donate">
      <label for="donation-amount" class="block font-montserratMedium">{{ t('gathering.donation_amount') }}</label>
      <div class="flex flex-wrap items-center gap-2 mt-2">
        <input
          id="donation-amount"
          v-model.number="amount"
          type="number"
          min="50"
          max="999999"
          step="1"
          required
          :disabled="busy"
          class="w-28 border border-sage rounded-lg px-3 py-2"
        />
        <button type="submit" :disabled="busy" class="rounded-full bg-radar px-4 py-2 font-montserratMedium text-charcoal disabled:opacity-60">
          {{ t(busy ? 'gathering.opening_checkout' : 'gathering.donate_card') }}
        </button>
      </div>
      <p v-if="errorMessage" role="alert" class="mt-2 text-sm text-red-700">{{ errorMessage }}</p>
    </form>
  </section>
</template>

<script setup lang="ts">
import type { DonationStatus, Gathering } from '~/types/gathering';

const props = defineProps<{ gathering: Gathering }>();
const emit = defineEmits<{ paid: [] }>();
const route = useRoute();
const { t } = useI18n();
const api = useGatherings();
const errorText = useApiErrorText();
const amount = ref<number | ''>(100);
const busy = ref(false);
const errorMessage = ref('');
let attemptId = '';
const sessionId = computed(() => (typeof route.query.session_id === 'string' ? route.query.session_id : ''));
const canceled = computed(() => route.query.checkout === 'canceled');
const receipt = ref<DonationStatus | 'checking' | 'unknown'>('checking');
const refresh = ref(0);

watch([amount, () => props.gathering.id], () => {
  attemptId = '';
  errorMessage.value = '';
});

async function donate() {
  if (busy.value || typeof amount.value !== 'number') return;
  busy.value = true;
  errorMessage.value = '';
  try {
    attemptId ||= crypto.randomUUID();
    const { url } = await api.checkout(props.gathering.id, amount.value, attemptId);
    await navigateTo(url, { external: true });
  } catch (error) {
    errorMessage.value = errorText(toApiError(error), 'errors.PAYMENT_UNAVAILABLE');
  } finally {
    busy.value = false;
  }
}

watch(
  [sessionId, () => props.gathering.id, refresh],
  ([session, id], _, onCleanup) => {
    if (!session) return;
    let active = true;
    let timer: ReturnType<typeof setTimeout>;
    onCleanup(() => {
      active = false;
      clearTimeout(timer);
    });
    receipt.value = 'checking';

    async function check(remaining: number) {
      try {
        const { status } = await api.receipt(id, session);
        if (!active) return;
        if (status === 'pending' && remaining > 0) {
          timer = setTimeout(() => void check(remaining - 1), 1500);
        } else {
          receipt.value = status;
          if (status === 'paid') emit('paid');
        }
      } catch {
        if (active) receipt.value = 'unknown';
      }
    }
    void check(4);
  },
  { immediate: true }
);
</script>
