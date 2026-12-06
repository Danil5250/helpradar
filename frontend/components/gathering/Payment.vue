<template>
  <!-- the author does not donate to their own gathering (the API refuses it too) -->
  <section v-if="!gathering.isOwner && (gathering.cardPaymentsEnabled || returned)" id="donate" class="mt-6 border-t border-sand pt-5">
    <template v-if="returned">
      <p role="status">{{ t(`gathering.payment_${view}`) }}</p>
      <button v-if="invoiceId && (view === 'pending' || view === 'unknown')" type="button" class="mt-2 underline text-forest" @click="refresh++">
        {{ t('gathering.check_payment') }}
      </button>
    </template>
    <!-- a donor may give again after a payment; the form waits only while the last payment is still being checked -->
    <form v-if="gathering.cardPaymentsEnabled && !(returned && (view === 'checking' || view === 'pending'))" class="mt-3" @submit.prevent="donate">
      <label for="donation-amount" class="block font-montserratMedium">{{ t('gathering.donation_amount') }}</label>
      <div class="flex flex-wrap items-center gap-2 mt-2">
        <input
          id="donation-amount"
          v-model.number="amount"
          type="number"
          min="1"
          max="999999"
          step="1"
          required
          :disabled="busy"
          class="w-28 border border-sage rounded-lg px-3 py-2"
        />
        <button
          type="submit"
          :disabled="busy"
          class="rounded-full border-2 border-radar bg-radar px-4 py-2 text-sm uppercase font-montserratMedium font-bold text-charcoal transition hover:ring-2 hover:ring-olive/40 disabled:opacity-60"
        >
          {{ t(busy ? 'gathering.opening_checkout' : 'gathering.donate_card') }}
        </button>
      </div>
      <p v-if="errorMessage" role="alert" class="mt-2 text-sm text-red-700">{{ errorMessage }}</p>
    </form>
  </section>
</template>

<script setup lang="ts">
import type { DonationStatus, Gathering } from '~/types/gathering';

type View = 'checking' | 'unknown' | 'paid' | 'pending' | 'failed' | 'reversed';

const props = defineProps<{ gathering: Gathering }>();
const emit = defineEmits<{ paid: [] }>();
const route = useRoute();
const { t } = useI18n();
const api = useGatherings();
const errorText = useApiErrorText();
const amount = ref<number | ''>(100);
const busy = ref(false);
const errorMessage = ref('');
// monobank sends the donor back to ?payment=mono without the invoice id, so we keep it ourselves
const invoiceId = ref('');
const returned = computed(() => route.query.payment === 'mono');
const receipt = ref<DonationStatus | 'checking' | 'unknown'>('checking');
const refresh = ref(0);

const VIEWS: Record<DonationStatus | 'checking' | 'unknown', View> = {
  checking: 'checking',
  unknown: 'unknown',
  created: 'pending',
  processing: 'pending',
  hold: 'pending',
  success: 'paid',
  failure: 'failed',
  expired: 'failed',
  reversed: 'reversed',
};
const view = computed(() => VIEWS[receipt.value]);

const storageKey = (id: number) => `helpradar:donation:${id}`;

function stored(id: number): string {
  try {
    return localStorage.getItem(storageKey(id)) ?? '';
  } catch {
    return '';
  }
}

watch(amount, () => {
  errorMessage.value = '';
});

async function donate() {
  if (busy.value || typeof amount.value !== 'number') return;
  busy.value = true;
  errorMessage.value = '';
  try {
    const { invoiceId: id, pageUrl } = await api.createPayment(props.gathering.id, amount.value);
    try {
      localStorage.setItem(storageKey(props.gathering.id), id);
    } catch {
      // without storage the donor can still pay; only the status check after the return is lost
    }
    await navigateTo(pageUrl, { external: true });
  } catch (error) {
    errorMessage.value = errorText(toApiError(error), 'errors.PAYMENT_UNAVAILABLE');
  } finally {
    busy.value = false;
  }
}

onMounted(() => {
  if (returned.value) invoiceId.value = stored(props.gathering.id);
  if (returned.value && !invoiceId.value) receipt.value = 'unknown';
});

watch([invoiceId, refresh], ([id], _, onCleanup) => {
  if (!id) return;
  let active = true;
  let timer: ReturnType<typeof setTimeout>;
  onCleanup(() => {
    active = false;
    clearTimeout(timer);
  });
  receipt.value = 'checking';

  async function check(remaining: number) {
    try {
      const { status } = await api.paymentStatus(id);
      if (!active) return;
      if (VIEWS[status] === 'pending' && remaining > 0) {
        timer = setTimeout(() => void check(remaining - 1), 2000);
      } else {
        receipt.value = status;
        if (status === 'success') emit('paid');
      }
    } catch {
      if (active) receipt.value = 'unknown';
    }
  }
  void check(5);
});
</script>
