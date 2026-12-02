<template>
  <div>
    <p>
      <span class="font-montserratRegular font-bold text-xl" data-test="gathering-collected">{{ formatMoney(total) }}</span>
      <span class="text-sm ml-1">{{ t('gathering.of', { sum: formatMoney(gathering.goal) }) }}</span>
    </p>
    <div
      class="h-2.5 mt-1 rounded-full bg-sand overflow-hidden"
      role="progressbar"
      aria-valuemin="0"
      aria-valuemax="100"
      :aria-valuenow="percent"
      :aria-label="t('gathering.progress', { percent })"
    >
      <div
        class="h-full rounded-full"
        :class="gathering.isUrgent && gathering.status === 'Active' ? 'bg-radar' : 'bg-forest'"
        :style="{ width: `${percent}%` }"
      />
    </div>
    <p class="flex items-center gap-2 mt-4 text-sm text-sage">
      <span class="break-all" data-test="gathering-jar">{{ jarLabel(gathering.jarUrl) }}</span>
      <button
        type="button"
        class="text-forest hover:text-olive"
        :aria-label="t('gathering.copy')"
        :title="t('gathering.copy')"
        data-test="gathering-copy"
        @click="copy"
      >
        <AppIcon name="copy" />
      </button>
    </p>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Gathering } from '~/types/gathering';
import { formatMoney, jarLabel, progressPercent } from '~/utils/gathering';

// Props
const props = defineProps<{ gathering: Gathering }>();

// Composables
const { show } = useFlash();

// Utils
const { t } = useI18n();

// Computed
const total = computed(() => props.gathering.collected + props.gathering.stripeCollected);
const percent = computed(() => progressPercent(total.value, props.gathering.goal));

// Methods
async function copy() {
  try {
    await navigator.clipboard.writeText(props.gathering.jarUrl);
    show(t('gathering.copied'));
  } catch {
    show(t('gathering.copy_failed'), 'alert');
  }
}
</script>
