<template>
  <ul class="grid grid-cols-2 md:grid-cols-3 gap-3">
    <li v-for="photo in photos" :key="photo.id">
      <button type="button" class="block w-full" :aria-label="t('open_photo')" @click="opened = photo">
        <img :src="photo.url" alt="" class="w-full h-40 object-cover rounded-lg" data-test="gathering-photo" />
      </button>
    </li>
    <li
      v-if="opened"
      class="fixed inset-0 bg-charcoal/80 flex items-center justify-center z-50"
      role="dialog"
      aria-modal="true"
      :aria-label="t('photo')"
      @click="opened = null"
    >
      <img :src="opened.url" alt="" class="max-w-[90vw] max-h-[85vh] rounded-lg" />
      <button ref="closeButton" type="button" class="absolute top-6 right-6 text-almost-white" :aria-label="t('close')" @keydown.esc="opened = null">
        <AppIcon name="close" class="h-8 w-8" />
      </button>
    </li>
  </ul>
</template>

<script setup lang="ts">
// Imports
import type { Photo } from '~/types/announcement';

// Props
defineProps<{ photos: Photo[] }>();

// Utils
const { t } = useI18n();

// Data
const opened = ref<Photo | null>(null);
const closeButton = ref<HTMLElement | null>(null);

// Watchers
watch(opened, async () => {
  await nextTick();
  closeButton.value?.focus();
});
</script>
