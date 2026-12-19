<template>
  <section class="bg-almost-white rounded-3xl p-5 md:p-6" data-test="notification-settings-section">
    <h2 class="font-kharkiv text-h5 xl:text-h4 mb-2">{{ t('notifications.settings_title') }}</h2>

    <div class="divide-y divide-sand">
      <!-- SRS 3.2.12.3(a): Phone privacy -->
      <div class="py-5 first:pt-3">
        <label class="block cursor-pointer select-none">
          <div class="flex items-start md:items-center justify-between gap-4">
            <div class="flex items-start md:items-center gap-3 min-w-0">
              <span
                class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full transition-colors"
                :class="showPhone ? 'bg-forest/10 text-forest' : 'bg-sand text-sage'"
              >
                <AppIcon :name="showPhone ? 'phone' : 'eye-off'" class="h-4 w-4" />
              </span>
              <div class="flex flex-wrap items-center gap-x-2.5 gap-y-1 min-w-0">
                <p class="font-montserratMedium text-base text-charcoal leading-snug">{{ t('notifications.phone_toggle_label') }}</p>
                <span
                  class="inline-flex items-center rounded-full px-2.5 py-0.5 text-xs font-montserratMedium whitespace-nowrap"
                  :class="showPhone ? 'bg-forest/10 text-forest' : 'bg-sand text-sage'"
                  data-test="phone-privacy-status-pill"
                >
                  {{ t(showPhone ? 'privacy.status_partner_only' : 'privacy.status_hidden') }}
                </span>
              </div>
            </div>
            <span class="relative inline-flex h-7 w-12 shrink-0 items-center mt-1 md:mt-0">
              <input
                type="checkbox"
                class="peer sr-only"
                :checked="showPhone"
                :disabled="savingPhone"
                data-test="phone-privacy-toggle"
                @change="togglePhone(($event.target as HTMLInputElement).checked)"
              />
              <span
                class="h-7 w-12 rounded-full border-2 border-sage bg-sand transition peer-checked:border-forest peer-checked:bg-forest peer-focus-visible:ring-2 peer-focus-visible:ring-olive/60 peer-disabled:opacity-60"
              />
              <span class="absolute left-1 h-5 w-5 rounded-full bg-almost-white shadow transition-transform peer-checked:translate-x-5" />
            </span>
          </div>
          <p class="mt-2.5 text-sm text-sage leading-relaxed md:pl-12">{{ t('notifications.phone_toggle_hint') }}</p>
        </label>
        <p
          v-if="!hasPhoneNumber"
          class="mt-2.5 md:ml-12 flex items-start gap-2 rounded-2xl bg-sand/60 px-3.5 py-2 text-xs text-charcoal leading-relaxed"
          data-test="phone-missing-hint"
        >
          <AppIcon name="info" class="h-4 w-4 text-forest shrink-0 mt-0.5" />
          <span>{{ t('notifications.phone_missing_hint') }}</span>
        </p>
      </div>

      <!-- SRS 3.2.12.3(c): Default search radius -->
      <div class="py-5" data-test="default-radius-selector">
        <div class="flex items-start md:items-center gap-3">
          <span class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full bg-sand text-forest">
            <AppIcon name="crosshair" class="h-4 w-4" />
          </span>
          <p class="font-montserratMedium text-base text-charcoal leading-snug">{{ t('notifications.default_radius_label') }}</p>
        </div>
        <p class="mt-2 text-sm text-sage leading-relaxed md:pl-12">{{ t('notifications.default_radius_hint') }}</p>
        <div class="mt-3 flex flex-wrap gap-2 md:pl-12" role="group" :aria-label="t('notifications.default_radius_label')">
          <button
            v-for="km in DEFAULT_SEARCH_RADII_KM"
            :key="km"
            type="button"
            class="rounded-full border-2 px-4 py-1.5 text-sm font-montserratMedium transition disabled:opacity-60"
            :class="
              defaultRadius === km
                ? 'border-forest bg-forest text-almost-white'
                : 'border-sand bg-almost-white text-charcoal hover:border-forest hover:text-forest'
            "
            :aria-pressed="defaultRadius === km"
            :disabled="savingRadius"
            :data-test="`default-radius-option-${km}`"
            @click="selectRadius(km)"
          >
            {{ t('radius_km', { km }) }}
          </button>
        </div>
      </div>

      <!-- SRS 3.2.12.3(b): Email notifications -->
      <div class="py-5 last:pb-1">
        <label class="block cursor-pointer select-none">
          <div class="flex items-start md:items-center justify-between gap-4">
            <div class="flex items-center gap-3 min-w-0">
              <span
                class="flex h-9 w-9 shrink-0 items-center justify-center rounded-full transition-colors"
                :class="enabled ? 'bg-forest/10 text-forest' : 'bg-sand text-sage'"
              >
                <AppIcon name="bell" class="h-4 w-4" />
              </span>
              <p class="font-montserratMedium text-base text-charcoal leading-snug min-w-0">{{ t('notifications.email_toggle_label') }}</p>
            </div>
            <span class="relative inline-flex h-7 w-12 shrink-0 items-center mt-1 md:mt-0">
              <input
                type="checkbox"
                class="peer sr-only"
                :checked="enabled"
                :disabled="savingEmail"
                data-test="email-notifications-toggle"
                @change="toggleEmail(($event.target as HTMLInputElement).checked)"
              />
              <span
                class="h-7 w-12 rounded-full border-2 border-sage bg-sand transition peer-checked:border-forest peer-checked:bg-forest peer-focus-visible:ring-2 peer-focus-visible:ring-olive/60 peer-disabled:opacity-60"
              />
              <span class="absolute left-1 h-5 w-5 rounded-full bg-almost-white shadow transition-transform peer-checked:translate-x-5" />
            </span>
          </div>
          <p class="mt-2.5 text-sm text-sage leading-relaxed md:pl-12">{{ t('notifications.email_toggle_hint') }}</p>
        </label>
      </div>
    </div>
  </section>
</template>

<script setup lang="ts">
// Imports
import { DEFAULT_SEARCH_RADII_KM, type DefaultSearchRadiusKm } from '~/types/announcement';

// Props
const props = defineProps<{
  enabled: boolean;
  showPhone: boolean;
  hasPhoneNumber: boolean;
  defaultRadius: DefaultSearchRadiusKm;
}>();

// Emits
const emit = defineEmits<{
  updated: [enabled: boolean];
  'updated-phone': [showPhone: boolean];
  'updated-radius': [radius: DefaultSearchRadiusKm];
}>();

// Composables
const profileApi = useProfile();
const { user } = useAuth();
const { show } = useFlash();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();

// Data
const savingEmail = ref(false);
const savingPhone = ref(false);
const savingRadius = ref(false);

// Methods
async function toggleEmail(next: boolean) {
  if (savingEmail.value || next === props.enabled) return;
  savingEmail.value = true;
  try {
    await profileApi.update({ emailNotificationsEnabled: next });
    emit('updated', next);
    show(t('notifications.settings_saved'));
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  } finally {
    savingEmail.value = false;
  }
}

async function togglePhone(next: boolean) {
  if (savingPhone.value || next === props.showPhone) return;
  savingPhone.value = true;
  try {
    await profileApi.update({ showPhoneToConfirmedPartner: next });
    emit('updated-phone', next);
    show(t('notifications.settings_saved'));
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  } finally {
    savingPhone.value = false;
  }
}

async function selectRadius(km: DefaultSearchRadiusKm) {
  if (savingRadius.value || km === props.defaultRadius) return;
  savingRadius.value = true;
  try {
    await profileApi.update({ defaultSearchRadiusKm: km });
    if (user.value) {
      user.value = { ...user.value, defaultSearchRadiusKm: km };
      const key = `feed.${user.value.id}.location`;
      try {
        const raw = sessionStorage.getItem(key);
        if (raw) {
          const saved = JSON.parse(raw);
          if (saved && typeof saved === 'object') {
            delete saved.radius;
            delete saved.mapScale;
            delete saved.customized;
            sessionStorage.setItem(key, JSON.stringify(saved));
          }
        }
      } catch {
        /* Ignore storage errors. */
      }
    }
    emit('updated-radius', km);
    show(t('notifications.settings_saved'));
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  } finally {
    savingRadius.value = false;
  }
}
</script>
