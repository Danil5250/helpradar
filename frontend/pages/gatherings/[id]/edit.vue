<template>
  <div class="mx-[2vw]">
    <LoadingSpinner v-if="loading" />
    <div v-else-if="problem" class="text-center my-10 max-w-xl mx-auto" role="alert">
      <p class="border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2 mb-6">{{ problem }}</p>
      <NuxtLink :to="`/gatherings/${route.params.id}`" class="font-bold underline hover:text-forest">{{ t('gathering.back_one') }}</NuxtLink>
    </div>
    <GatheringForm v-else :categories="categories" :initial="gathering" />
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Category } from '~/types/announcement';
import type { Gathering } from '~/types/gathering';

// Composables
const announcements = useAnnouncements();
const gatherings = useGatherings();

// Utils
const { t } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => `${t('gathering.edit')} - HelpRadar`) });

// Data
const gathering = ref<Gathering | null>(null);
const categories = ref<Category[]>([]);
const loading = ref(true);
const problem = ref('');

// Lifecycle
onMounted(async () => {
  try {
    [gathering.value, categories.value] = await Promise.all([gatherings.get(String(route.params.id)), announcements.categories()]);
    if (!gathering.value.isOwner) problem.value = t('errors.GATHERING_NOT_AUTHOR');
    else if (gathering.value.status !== 'Active') problem.value = t('errors.GATHERING_ACTION_UNAVAILABLE');
  } catch (error) {
    problem.value = errorText(toApiError(error), 'errors.GATHERINGS_UNAVAILABLE');
  } finally {
    loading.value = false;
  }
});
</script>
