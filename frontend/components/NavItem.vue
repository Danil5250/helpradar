<template>
  <NuxtLink :to="to" class="relative flex flex-col items-start">
    <span
      class="lg:text-pl md:text-pxl text-base uppercase whitespace-nowrap cursor-pointer hover:text-forest"
      :class="active ? 'font-bold text-forest' : 'text-charcoal'"
    >
      <div class="my-2">
        {{ text
        }}<span
          v-if="badge"
          class="ml-1 inline-block min-w-[1.25rem] rounded-full bg-radar px-1 text-center text-xs font-bold text-charcoal"
          data-test="nav-badge"
          >{{ badge }}</span
        >
      </div>
    </span>
    <div v-if="!isLast" class="lg:mt-0 md:mt-3 md:w-full md:border-b sm:mt-0 sm:w-full sm:border-b lg:border-0 md:border-sand-dark sm:border-sand-dark" />
    <span
      v-if="active"
      class="lg:absolute md:hidden lg:bottom-[-8px] lg:left-0 lg:w-full lg:h-1 lg:bg-radar lg:rounded-full lg:transition-all lg:duration-300 lg:ease-in-out"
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
