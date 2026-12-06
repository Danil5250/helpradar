<template>
  <div class="max-w-screen-lg mx-auto p-4">
    <LoadingSpinner v-if="loading" />
    <div v-else-if="problem" class="text-center my-16" role="alert">
      <p class="inline-block border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3 mb-6" data-test="gathering-problem">{{ problem }}</p>
      <div>
        <AppButton to="/gatherings" variant="secondary">{{ t('gathering.back') }}</AppButton>
      </div>
    </div>
    <template v-else-if="gathering">
      <h1 class="xl:text-h3 sm:text-h4 font-kharkiv uppercase text-center break-words" data-test="gathering-title">{{ gathering.title }}</h1>
      <div class="flex flex-col xl:flex-row gap-8 mt-8">
        <div class="w-full xl:w-3/5 order-2 xl:order-1">
          <p class="text-lg whitespace-pre-line break-words">{{ gathering.description }}</p>
          <dl class="mt-6">
            <dt class="text-sm text-sage">{{ t('gathering.who') }}</dt>
            <dd class="font-montserratMedium mb-4 break-words">{{ gathering.whoNeedsHelp }}</dd>
            <dt class="text-sm text-sage">{{ t('gathering.where') }}</dt>
            <dd class="font-montserratMedium mb-6 break-words">{{ gathering.whereSpent }}</dd>
          </dl>
          <GatheringPhotos v-if="gathering.photos.length" :photos="gathering.photos" />
        </div>
        <aside class="w-full xl:w-2/5 order-1 xl:order-2 bg-almost-white rounded-3xl py-8 self-start">
          <GatheringBadges :gathering="gathering" />
          <div class="px-6">
            <div class="flex items-center my-6">
              <img :src="gathering.author.avatarUrl" alt="" class="w-16 h-16 rounded-full object-cover mr-3" />
              <div>
                <p class="text-sm text-sage">{{ t('gathering.author') }}</p>
                <NuxtLink :to="`/users/${gathering.author.id}`" class="font-montserratMedium underline hover:text-forest">{{ gathering.author.name }}</NuxtLink>
                <span v-if="gathering.author.rating" class="ml-2">★ {{ gathering.author.rating.toFixed(1) }}</span>
              </div>
            </div>
            <p class="flex items-center mb-6">
              <AppIcon name="calendar" class="mr-2 text-forest" />{{
                gathering.closedAt ? t('gathering.closed_on', { date: formatDate(gathering.closedAt, locale) }) : formatDate(gathering.createdAt, locale)
              }}
            </p>
            <p v-if="gathering.status === 'Active'" class="flex items-center -mt-3 mb-6" data-test="gathering-expires">
              <AppIcon name="clock" class="mr-2 text-forest" />{{
                ended ? t('gathering.ended') : t('gathering.expires_on', { date: formatDate(gathering.expiresAt, locale) })
              }}
            </p>
            <GatheringProgress :gathering="gathering" />
            <GatheringPayment :gathering="gathering" @paid="load" />
            <p v-if="gathering.status === 'Active'" class="text-sm text-sage my-5">{{ t('gathering.jar_note') }}</p>
            <GatheringActions
              :gathering="gathering"
              manage
              detailed
              class="mt-5 w-full max-w-sm mx-auto"
              @updated="gathering = $event"
              @deleted="navigateTo('/gatherings/mine')"
            />
            <div v-if="!gathering.isOwner" class="mt-3 w-full max-w-sm mx-auto">
              <ReportButton target-type="Gathering" :target-id="gathering.id" block />
            </div>
            <!-- SRS 3.2.21: the author learns why an administrator suspended the gathering or asks for changes -->
            <p
              v-if="gathering.isOwner && gathering.moderationNote"
              class="mt-5 rounded-2xl bg-red-50 text-red-900 text-sm px-4 py-3"
              role="status"
              data-test="moderation-note"
            >
              {{ t(gathering.status === 'Hidden' ? 'report.suspended_note' : 'report.changes_note') }} {{ gathering.moderationNote }}
            </p>
          </div>
        </aside>
      </div>
      <GatheringReport v-if="gathering.status === 'Closed'" :gathering="gathering" @updated="gathering = $event" />
    </template>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Gathering } from '~/types/gathering';

// Composables
const gatherings = useGatherings();

// Data
const gathering = ref<Gathering | null>(null);
const loading = ref(true);
const problem = ref('');

// Utils
const { t, locale } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();
useHead({ title: computed(() => (gathering.value ? `${gathering.value.title} - HelpRadar` : t('gathering.helmet'))) });

// Computed
const ended = computed(() => !!gathering.value && new Date(gathering.value.expiresAt).getTime() <= Date.now());

// Methods
async function load() {
  try {
    gathering.value = await gatherings.get(String(route.params.id));
  } catch (error) {
    problem.value = errorText(toApiError(error), 'errors.GATHERINGS_UNAVAILABLE');
  } finally {
    loading.value = false;
  }
  await nextTick();
  if (route.hash === '#report') document.getElementById('report')?.scrollIntoView({ block: 'start' });
  if (route.hash === '#donate') document.getElementById('donate')?.scrollIntoView({ block: 'center' });
}

// Lifecycle
onMounted(load);
</script>
