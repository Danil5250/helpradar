<template>
  <div class="px-4 mt-[2vh] max-w-screen-lg mx-auto">
    <LoadingSpinner v-if="loading" />

    <div v-else-if="problem" class="text-center my-16" role="alert">
      <p class="inline-block border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3 mb-6" data-test="public-problem">{{ problem.text }}</p>
      <div>
        <AppButton v-if="problem.retry" class="mr-3" @click="load">{{ t('try_again') }}</AppButton>
        <AppButton to="/main" variant="secondary">{{ t('back_to_list') }}</AppButton>
      </div>
    </div>

    <template v-else-if="user">
      <div class="bg-almost-white rounded-3xl p-6 flex flex-col md:flex-row items-center gap-6">
        <img :src="user.avatarUrl" alt="" class="w-32 h-32 rounded-full object-cover border-4 border-sand" />
        <div class="flex flex-col gap-2 items-center md:items-start text-center md:text-left">
          <h1 class="font-kharkiv text-h4 xl:text-h3" data-test="public-name">{{ user.name }}</h1>
          <div
            v-if="user.phoneNumber"
            class="inline-flex flex-wrap items-center justify-center md:justify-start gap-2 rounded-2xl border border-forest/25 bg-forest/5 px-3.5 py-2 max-w-full"
            data-test="public-phone-box"
          >
            <AppIcon name="phone" class="h-4 w-4 text-forest shrink-0" />
            <a :href="`tel:${user.phoneNumber}`" class="font-montserratMedium text-sm text-forest underline hover:text-olive" data-test="public-phone">{{
              user.phoneNumber
            }}</a>
            <span class="rounded-full bg-forest/15 px-2.5 py-0.5 text-xs font-montserratMedium text-forest">{{ t('privacy.partner_unlocked_badge') }}</span>
          </div>
          <div
            v-else-if="user.phoneHidden"
            class="inline-flex flex-col sm:flex-row sm:flex-wrap items-center justify-center md:justify-start gap-1.5 sm:gap-2.5 rounded-2xl border border-sand bg-sand/60 px-3.5 py-2 text-sm max-w-full"
            data-test="public-phone-hidden"
          >
            <span class="inline-flex items-center gap-2 font-montserratMedium text-charcoal/80">
              <AppIcon name="eye-off" class="h-4 w-4 text-sage shrink-0" />
              <span class="tracking-wider select-none" aria-hidden="true">+380 ** *** ** **</span>
            </span>
            <span class="text-xs text-sage text-center md:text-left">{{ t('privacy.phone_hidden_hint') }}</span>
          </div>
          <p class="text-sm">
            <span class="bg-sand rounded-full px-3 py-1">{{ t(user.role === 'volunteer' ? 'role_volunteer' : 'role_person_in_need') }}</span>
          </p>
          <p v-if="user.city" class="flex items-center gap-1 text-sm"><AppIcon name="pin" class="h-4 w-4 text-forest" />{{ user.city }}</p>
          <div v-if="user.rating" class="flex items-center gap-2" data-test="public-rating">
            <ProfileRatingStars :value="user.rating" />
            <span class="text-sm text-sage">({{ t('reviews_count', { count: user.reviewsCount }) }})</span>
          </div>
          <p class="text-xs text-sage">{{ t('member_since', { date: formatDate(user.registeredAt, locale) }) }}</p>
          <ReportButton v-if="me?.id !== user.id" target-type="User" :target-id="user.id" compact />
        </div>
      </div>

      <!-- SRS 3.2.15.3: public activity statistics -->
      <section v-if="user.statistics" class="mt-6" aria-labelledby="public-stats-heading" data-test="public-statistics">
        <h2 id="public-stats-heading" class="sr-only">{{ t('stats.public_title') }}</h2>
        <div class="grid grid-cols-1 md:grid-cols-3 gap-4">
          <AdminStatTile
            icon="check-circle"
            :label="t(user.role === 'volunteer' ? 'stats.tile.help_provided' : 'stats.tile.help_received')"
            :value="formatStatNumber(user.statistics.helpCompleted, locale)"
            :hint="t('stats.period_hint.all')"
            data-test="public-stat-help"
          />
          <AdminStatTile
            :icon="user.role === 'volunteer' ? 'send' : 'plus'"
            :label="t(user.role === 'volunteer' ? 'stats.tile.responses_sent' : 'stats.tile.requests_created')"
            :value="formatStatNumber(user.statistics.requestsCount, locale)"
            :hint="t('stats.period_hint.all')"
            data-test="public-stat-requests"
          />
          <AdminStatTile
            icon="wallet"
            :label="t('stats.tile.funds_raised')"
            :value="formatStatCurrency(user.statistics.fundsRaised, locale)"
            :hint="
              user.statistics.gatheringsCount > 0
                ? t('stats.hint.gatherings_count', { count: formatStatNumber(user.statistics.gatheringsCount, locale) })
                : t('stats.hint.in_gatherings')
            "
            data-test="public-stat-funds"
          />
        </div>
      </section>

      <div v-if="user.role === 'volunteer'" class="bg-almost-white rounded-3xl p-6 mt-8">
        <ProfileReviewsList :user-id="user.id" @updated="load" />
      </div>
    </template>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { PublicProfile } from '~/types/profile';

// Composables
const profileApi = useProfile();

// Data
const user = ref<PublicProfile | null>(null);
const loading = ref(true);
const problem = ref<{ text: string; retry: boolean } | null>(null);

// Utils
const { t, locale } = useI18n();
const { user: me } = useAuth();
const route = useRoute();
const errorText = useApiErrorText();
useHead({ title: computed(() => (user.value ? `${user.value.name} - HelpRadar` : t('helmet_public_profile'))) });

// Methods
async function load() {
  loading.value = true;
  problem.value = null;
  try {
    user.value = await profileApi.publicProfile(String(route.params.id));
  } catch (error) {
    const apiError = toApiError(error);
    problem.value = {
      text: errorText(apiError, 'errors.PROFILE_UNAVAILABLE'),
      retry: apiError.code !== 'USER_NOT_FOUND' && apiError.code !== 'PROFILE_BLOCKED',
    };
  } finally {
    loading.value = false;
  }
}

// Lifecycle
onMounted(load);
</script>
