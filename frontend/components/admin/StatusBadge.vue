<template>
  <!-- the state is always written out: colour only supports the text (WCAG 1.4.1) -->
  <span class="inline-flex items-center gap-1.5 rounded-full px-3 py-0.5 text-xs font-montserratMedium whitespace-nowrap" :class="look">
    <span class="h-1.5 w-1.5 rounded-full bg-current" aria-hidden="true" />{{ label }}
  </span>
</template>

<script setup lang="ts">
// Props
const props = defineProps<{ status: string; kind?: 'user' | 'content' | 'complaint' }>();

// Utils
const { t, te } = useI18n();

// Constants
const LOOKS: Record<string, string> = {
  Active: 'bg-olive/15 text-forest',
  Visible: 'bg-olive/15 text-forest',
  Resolved: 'bg-olive/15 text-forest',
  Completed: 'bg-olive/15 text-forest',
  Pending: 'bg-radar/15 text-charcoal',
  InReview: 'bg-radar/15 text-charcoal',
  InProgress: 'bg-radar/15 text-charcoal',
  Unverified: 'bg-sand text-charcoal',
  Closed: 'bg-sand text-charcoal',
  Rejected: 'bg-sand text-charcoal',
  Hidden: 'bg-red-50 text-red-800',
  Blocked: 'bg-red-50 text-red-800',
  Deleted: 'bg-red-50 text-red-800',
};

// Computed
const look = computed(() => LOOKS[props.status] ?? 'bg-sand text-charcoal');
const label = computed(() => {
  const key = `admin.status.${props.status}`;
  return te(key) ? t(key) : props.status;
});
</script>
