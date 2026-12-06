<template>
  <!-- one look for every button of the site; with `to` or `href` it renders a link that looks the same -->
  <NuxtLink v-if="to !== undefined" :to="to" :class="looks" :aria-disabled="disabled || undefined"><slot /></NuxtLink>
  <a v-else-if="href !== undefined" :href="href" :class="looks" :aria-disabled="disabled || undefined"><slot /></a>
  <button v-else :type="type" :disabled="disabled || loading" :aria-busy="loading || undefined" :class="looks" @click="emit('click', $event)">
    <span v-if="loading" class="inline-block h-4 w-4 shrink-0 animate-spin rounded-full border-2 border-current border-t-transparent" aria-hidden="true" />
    <slot />
  </button>
</template>

<script setup lang="ts">
// Imports
import type { RouteLocationRaw } from 'vue-router';
import { buttonClasses, type ButtonSize, type ButtonVariant } from '~/utils/button';

// Props
const props = withDefaults(
  defineProps<{
    variant?: ButtonVariant;
    size?: ButtonSize;
    /** stretch to the width of the parent */
    block?: boolean;
    to?: RouteLocationRaw;
    href?: string;
    type?: 'button' | 'submit';
    disabled?: boolean;
    loading?: boolean;
  }>(),
  { variant: 'primary', size: 'md', block: false, to: undefined, href: undefined, type: 'button', disabled: false, loading: false }
);

// Emits
const emit = defineEmits<{ click: [event: MouseEvent] }>();

// Computed
const looks = computed(() => [
  buttonClasses(props.variant, props.size, props.block),
  { 'pointer-events-none opacity-60': props.disabled && !props.loading && (props.to !== undefined || props.href !== undefined) },
]);
</script>
