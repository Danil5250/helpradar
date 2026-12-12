<template>
  <template v-for="(part, index) in parts" :key="index"
    ><mark v-if="part.match" class="rounded bg-amber-200 text-charcoal">{{ part.text }}</mark
    ><template v-else>{{ part.text }}</template></template
  >
</template>

<script setup lang="ts">
import { highlightParts } from '~/utils/feedFilters';
const props = defineProps<{ text: string; query?: string }>();
const parts = computed(() => highlightParts(props.text, props.query));
</script>
