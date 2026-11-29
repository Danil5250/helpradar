<template>
  <span
    v-if="role === 'volunteer' || role === 'person_in_need'"
    class="inline-block rounded-full px-2 py-0.5 text-xs leading-4 font-bold whitespace-nowrap"
    :class="role === 'volunteer' ? 'bg-[#EBF1DC] text-forest-dark' : 'bg-[#FFF0DC] text-[#7A3E00]'"
    >{{ t(role === 'volunteer' ? 'role_volunteer' : 'chat.person_in_need') }}</span
  >
</template>

<script setup lang="ts">
// Props
defineProps<{ role: string }>();

// Utils
const { t } = useI18n();
</script>
