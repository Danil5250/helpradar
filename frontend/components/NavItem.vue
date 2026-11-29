<template>
  <NuxtLink :to="to" class="relative flex flex-col items-start">
    <span class="xl:text-pl md:text-pxl sm:text-ps uppercase cursor-pointer hover:text-forest" :class="active ? 'font-bold text-forest' : 'text-charcoal'">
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
    <div v-if="!isLast" class="xl:mt-0 md:mt-3 md:w-[90%] md:border-b sm:mt-0 sm:w-[100%] sm:border-b xl:border-0 md:border-sand-dark sm:border-sand-dark" />
    <span
      v-if="active"
      class="xl:absolute md:hidden xl:bottom-[-8px] xl:left-0 xl:w-full xl:h-1 xl:bg-radar xl:rounded-full xl:transition-all xl:duration-300 xl:ease-in-out"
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
