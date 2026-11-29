<template>
  <span
    v-if="role === 'volunteer' || role === 'person_in_need'"
    class="inline-block rounded-full px-2 py-0.5 text-xs font-montserratRegular font-bold"
    :class="role === 'volunteer' ? 'bg-olive/15 text-forest' : 'bg-radar/15 text-charcoal'"
    >{{ t(role === 'volunteer' ? 'role_volunteer' : 'chat.person_in_need') }}</span
  >
</template>

<script setup lang="ts">
// Props
defineProps<{ role: string }>();

// Utils
const { t } = useI18n();
</script>
