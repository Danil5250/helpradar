<template>
  <div class="bg-almost-white rounded-3xl p-5 flex flex-col gap-1 min-w-0" :data-test="dataTest">
    <p class="text-sm text-sage flex items-center gap-2"><AppIcon v-if="icon" :name="icon" class="h-4 w-4 text-forest" />{{ label }}</p>
    <p class="font-kharkiv text-h4 leading-none mt-2 break-words" :class="accent ? 'text-radar' : 'text-charcoal'">{{ value }}</p>
    <p v-if="hint" class="text-xs text-sage mt-1">{{ hint }}</p>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { IconName } from '~/types/icon';

// Props
withDefaults(defineProps<{ label: string; value: string; hint?: string; icon?: IconName; accent?: boolean; dataTest?: string }>(), {
  hint: '',
  icon: undefined,
  accent: false,
  dataTest: undefined,
});
</script>
