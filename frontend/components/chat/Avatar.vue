<template>
  <span
    class="relative inline-flex items-center justify-center w-11 h-11 shrink-0 rounded-full text-almost-white font-montserratRegular font-bold"
    :class="role === 'volunteer' ? 'bg-forest' : 'bg-sage'"
    aria-hidden="true"
  >
    {{ initials(name) }}
    <span class="absolute bottom-0 right-0 w-3 h-3 rounded-full border-2 border-almost-white" :class="online ? 'bg-forest' : 'bg-sand-dark'" />
  </span>
</template>

<script setup lang="ts">
// Imports
import { initials } from '~/utils/chat';

// Props
defineProps<{ name: string; role: string; online: boolean }>();
</script>
