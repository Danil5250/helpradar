<template>
  <NuxtLink :to="to" class="relative flex items-center py-4 lg:py-0" :class="!isLast ? 'border-b border-sand-dark lg:border-0' : ''">
    <span
      class="inline-flex items-center gap-2 lg:text-pl md:text-pxl text-base uppercase leading-none whitespace-nowrap cursor-pointer hover:text-forest transition-colors"
      :class="active ? 'font-bold text-forest' : 'text-charcoal'"
    >
      <span>{{ text }}</span>
      <span
        v-if="badge"
        class="inline-flex items-center justify-center min-w-[1.25rem] h-5 rounded-full bg-radar px-1.5 text-xs font-bold leading-none text-charcoal"
        data-test="nav-badge"
        >{{ badge }}</span
      >
    </span>
    <span
      v-if="active"
      class="hidden lg:block lg:absolute lg:bottom-[-8px] lg:left-0 lg:w-full lg:h-1 lg:bg-radar lg:rounded-full lg:transition-all lg:duration-300 lg:ease-in-out"
    />
  </NuxtLink>
</template>

<script setup lang="ts">
// Utils
const route = useRoute();
const props = withDefaults(defineProps<{ text?: string; to: string; isLast?: boolean; badge?: number; nested?: boolean }>(), {
  text: '',
  isLast: false,
  badge: 0,
  nested: false,
});

// Computed
const active = computed(() => route.path === props.to || (props.nested && route.path.startsWith(`${props.to}/`)));
</script>
