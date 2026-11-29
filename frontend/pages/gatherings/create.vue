<template>
  <div class="mx-[2vw]">
    <LoadingSpinner v-if="loading" />
    <p v-else-if="problem" class="text-center my-10 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2 max-w-xl mx-auto" role="alert">
      {{ problem }}
    </p>
    <GatheringForm v-else :categories="categories" />
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Category } from '~/types/announcement';

// Composables
const { canPublish } = useAuth();
const announcements = useAnnouncements();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => `${t('gathering.create')} - HelpRadar`) });

// Data
const categories = ref<Category[]>([]);
const loading = ref(true);
const problem = ref('');

// Lifecycle
onMounted(async () => {
  try {
    if (!canPublish.value) problem.value = t('errors.GATHERING_ROLE_NOT_ALLOWED');
    else categories.value = await announcements.categories();
  } catch (error) {
    problem.value = errorText(toApiError(error));
  } finally {
    loading.value = false;
  }
});
</script>
