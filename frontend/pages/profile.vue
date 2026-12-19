<template>
  <div class="px-4 mt-[2vh]">
    <h1 class="font-kharkiv text-h5 sm:text-h3 xl:text-h2 break-words">{{ t('my_profile') }}</h1>

    <LoadingSpinner v-if="loading" />

    <div v-else-if="loadError" class="my-10 text-center" role="alert">
      <p class="inline-block mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2">{{ loadError }}</p>
      <div>
        <AppButton variant="secondary" @click="load">{{ t('try_again') }}</AppButton>
      </div>
    </div>

    <div v-else-if="profile" class="flex flex-col xl:flex-row gap-8 mt-6">
      <aside class="xl:w-1/3 bg-almost-white rounded-3xl p-6 self-start w-full flex flex-col items-center text-center gap-2">
        <ProfileAvatarUploader :url="profile.avatarUrl" @uploaded="avatarUploaded" />
        <p class="font-montserratMedium text-xl mt-2" data-test="profile-name">{{ profile.firstName }} {{ profile.lastName }}</p>
        <p class="text-sm">
          <span class="bg-sand rounded-full px-3 py-1">{{ t(`role_${profile.role}`) }}</span>
        </p>
        <p v-if="profile.city" class="flex items-center gap-1 text-sm"><AppIcon name="pin" class="h-4 w-4 text-forest" />{{ profile.city }}</p>
        <div v-if="profile.rating" class="flex items-center gap-2" data-test="profile-rating">
          <ProfileRatingStars :value="profile.rating" />
          <span class="text-sm text-sage">({{ t('reviews_count', { count: profile.reviewsCount }) }})</span>
        </div>
        <p class="text-xs text-sage">{{ t('member_since', { date: formatDate(profile.createdAt, locale) }) }}</p>
        <NuxtLink
          v-if="profile.role !== 'administrator'"
          :to="`/users/${profile.id}`"
          class="mt-2 underline font-montserratMedium hover:text-forest"
          data-test="public-link"
          >{{ t('view_public_profile') }}</NuxtLink
        >
      </aside>

      <section class="xl:w-2/3 w-full flex flex-col gap-6">
        <!-- SRS 3.2.13.2: "Statistics" tab in the personal profile -->
        <div
          v-if="hasStatisticsTab"
          class="inline-flex self-start rounded-full border-2 border-forest overflow-hidden bg-almost-white"
          role="tablist"
          :aria-label="t('my_profile')"
        >
          <button
            id="profile-tab-personal"
            type="button"
            role="tab"
            aria-controls="profile-panel-personal"
            :aria-selected="activeTab === 'personal'"
            class="flex items-center gap-2 px-5 py-2.5 text-sm font-montserratMedium transition"
            :class="activeTab === 'personal' ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
            data-test="profile-tab-personal"
            @click="selectTab('personal')"
          >
            <AppIcon name="user" class="h-4 w-4" />{{ t('personal_data') }}
          </button>
          <button
            id="profile-tab-statistics"
            type="button"
            role="tab"
            aria-controls="profile-panel-statistics"
            :aria-selected="activeTab === 'statistics'"
            class="flex items-center gap-2 px-5 py-2.5 text-sm font-montserratMedium transition"
            :class="activeTab === 'statistics' ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
            data-test="profile-tab-statistics"
            @click="selectTab('statistics')"
          >
            <AppIcon name="chart" class="h-4 w-4" />{{ t('stats.tab') }}
          </button>
        </div>

        <div v-show="showStatistics" id="profile-panel-statistics" role="tabpanel" aria-labelledby="profile-tab-statistics">
          <ProfileStatisticsPanel v-if="showStatistics" />
        </div>

        <div v-show="!showStatistics" id="profile-panel-personal" role="tabpanel" aria-labelledby="profile-tab-personal" class="flex flex-col gap-8">
          <div class="bg-almost-white rounded-3xl p-6">
            <div class="flex flex-wrap items-center justify-between gap-4 mb-4">
              <h2 class="font-kharkiv text-h5 xl:text-h4">{{ t('personal_data') }}</h2>
              <AppButton v-if="!editing" variant="secondary" data-test="profile-edit" @click="editing = true">{{ t('editUPPER') }}</AppButton>
            </div>

            <p v-if="profile.pendingEmail" class="mb-4 border-l-4 border-sage bg-sand rounded-r-lg px-3 py-2" role="status" data-test="pending-email">
              {{ t('pending_email', { email: profile.pendingEmail }) }}
            </p>

            <ProfileForm v-if="editing" :profile="profile" @saved="saved" @cancel="editing = false" />

            <dl v-else class="grid grid-cols-1 md:grid-cols-2 gap-x-6 gap-y-4" data-test="profile-view">
              <div>
                <dt class="text-sm text-sage">{{ t('name') }}</dt>
                <dd class="font-montserratMedium">{{ profile.firstName }}</dd>
              </div>
              <div>
                <dt class="text-sm text-sage">{{ t('surname') }}</dt>
                <dd class="font-montserratMedium">{{ profile.lastName }}</dd>
              </div>
              <div>
                <dt class="text-sm text-sage">{{ t('email') }}</dt>
                <dd class="font-montserratMedium break-all">{{ profile.email }}</dd>
              </div>
              <div>
                <dt class="text-sm text-sage">{{ t('telephone_number') }}</dt>
                <dd class="font-montserratMedium flex flex-wrap items-center gap-2">
                  <span>{{ profile.phoneNumber || '—' }}</span>
                  <span
                    v-if="profile.phoneNumber"
                    class="inline-flex items-center gap-1 rounded-full px-2.5 py-0.5 text-xs font-montserratMedium"
                    :class="profile.showPhoneToConfirmedPartner ? 'bg-forest/10 text-forest' : 'bg-sand text-sage'"
                    data-test="profile-phone-privacy-badge"
                  >
                    <AppIcon :name="profile.showPhoneToConfirmedPartner ? 'lock' : 'eye-off'" class="h-3 w-3 shrink-0" />
                    {{ t(profile.showPhoneToConfirmedPartner ? 'privacy.own_badge_partner' : 'privacy.own_badge_hidden') }}
                  </span>
                </dd>
              </div>
              <div>
                <dt class="text-sm text-sage">{{ t('city_of_living') }}</dt>
                <dd class="font-montserratMedium">
                  {{ profile.city || '—' }}<span v-if="profile.region" class="text-sage text-sm"> ({{ profile.region }})</span>
                </dd>
              </div>
              <div v-if="profile.role === 'person_in_need'">
                <dt class="text-sm text-sage">{{ t('street') }}</dt>
                <dd class="font-montserratMedium">{{ profile.street || '—' }}</dd>
              </div>
              <div v-if="profile.role === 'volunteer'" class="md:col-span-2">
                <dt class="text-sm text-sage">{{ t('help_types') }}</dt>
                <dd class="flex flex-wrap gap-2 mt-1">
                  <span v-for="type in profile.supports" :key="type" class="bg-sand rounded-full px-3 py-1 text-sm font-montserratMedium">{{
                    t(`support.${type}`)
                  }}</span>
                  <span v-if="profile.supports.length === 0">—</span>
                </dd>
              </div>
              <div class="md:col-span-2">
                <dt class="text-sm text-sage">{{ t('about_me') }}</dt>
                <dd class="whitespace-pre-line break-words">{{ profile.aboutMe || '—' }}</dd>
              </div>
            </dl>
          </div>

          <div v-if="profile.role === 'volunteer' && !showStatistics" class="bg-almost-white rounded-3xl p-6">
            <ProfileReviewsList :user-id="profile.id" @updated="load" />
          </div>

          <ProfileNotificationSettings
            :enabled="profile.emailNotificationsEnabled"
            :show-phone="profile.showPhoneToConfirmedPartner"
            :has-phone-number="Boolean(profile.phoneNumber)"
            :default-radius="profile.defaultSearchRadiusKm"
            @updated="
              (value) => {
                if (profile) profile.emailNotificationsEnabled = value;
              }
            "
            @updated-phone="
              (value) => {
                if (profile) profile.showPhoneToConfirmedPartner = value;
              }
            "
            @updated-radius="
              (value) => {
                if (profile) profile.defaultSearchRadiusKm = value;
              }
            "
          />

          <ProfileDeleteAccountSection />
        </div>
      </section>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Profile, ProfileUpdated } from '~/types/profile';

// Composables
const profileApi = useProfile();
const { fetchMe, sessionEnded } = useAuth();
const { show } = useFlash();

// Utils
const { t, locale } = useI18n();
const route = useRoute();
const router = useRouter();
const errorText = useApiErrorText();
definePageMeta({ middleware: 'auth' });
useHead({ title: computed(() => t('helmet_profile')) });

// Data
const profile = ref<Profile | null>(null);
const loading = ref(true);
const loadError = ref('');
const editing = ref(false);

// Computed
const activeTab = computed(() => (route.query.tab === 'statistics' ? 'statistics' : 'personal'));
const hasStatisticsTab = computed(() => profile.value?.role === 'volunteer' || profile.value?.role === 'person_in_need');
const showStatistics = computed(() => activeTab.value === 'statistics' && hasStatisticsTab.value);

// Methods
function selectTab(tab: 'personal' | 'statistics') {
  const query = { ...route.query };
  if (tab === 'statistics') query.tab = 'statistics';
  else delete query.tab;
  void router.replace({ query });
}
async function load() {
  loading.value = true;
  loadError.value = '';
  try {
    profile.value = await profileApi.get();
  } catch (error) {
    const apiError = toApiError(error);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo('/login');
      return;
    }
    loadError.value = errorText(apiError, 'errors.PROFILE_UNAVAILABLE');
  } finally {
    loading.value = false;
  }
}

async function saved(result: ProfileUpdated) {
  profile.value = result.profile;
  editing.value = false;
  if (!result.emailChange) show(t('profile_updated'));
  else show(t(result.emailChange.emailQueued ? 'profile_updated_email_queued' : 'profile_updated_email_sent'));
  // the header shows the name and the avatar from the session.
  await fetchMe();
}

async function avatarUploaded(url: string) {
  if (profile.value) profile.value.avatarUrl = url;
  show(t('profile_updated'));
  await fetchMe();
}

// Lifecycle
onMounted(load);
</script>
