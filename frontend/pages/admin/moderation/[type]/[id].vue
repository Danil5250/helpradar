<template>
  <AdminShell :title="item?.target.label || t('admin.moderation.title')">
    <template #actions>
      <AppButton :to="backTo" variant="secondary">{{ backLabel }}</AppButton>
    </template>

    <LoadingSpinner v-if="loading" />
    <p v-else-if="problem" class="border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>

    <template v-else-if="item">
      <!-- SRS 3.2.21.3 step 2: an opened item is reserved for one administrator -->
      <div
        v-if="item.lock"
        class="mb-5 flex flex-col sm:flex-row sm:items-center gap-3 rounded-2xl px-4 py-3"
        :class="lockedByOther ? 'bg-red-50 text-red-900' : 'bg-olive/10 text-forest'"
        role="status"
        data-test="lock-banner"
      >
        <AppIcon name="lock" class="h-5 w-5 shrink-0" />
        <p class="flex-1 text-sm">
          {{
            lockedByOther
              ? t('admin.moderation.locked_other', { name: item.lock.adminName, time: time(item.lock.lockedUntil) })
              : t('admin.moderation.locked_mine', { time: time(item.lock.lockedUntil) })
          }}
        </p>
        <AppButton v-if="!lockedByOther" size="sm" variant="secondary" block class="sm:w-auto" @click="release">{{ t('admin.moderation.release') }}</AppButton>
      </div>

      <div class="grid grid-cols-1 xl:grid-cols-3 gap-4">
        <!-- the object -->
        <section class="bg-almost-white rounded-3xl p-5 md:p-7 xl:col-span-2 min-w-0">
          <div class="flex flex-wrap items-center gap-2 mb-4">
            <span class="rounded-full bg-sage text-almost-white text-xs px-3 py-0.5">{{ t(`admin.type.${item.target.type}`) }}</span>
            <AdminStatusBadge :status="item.target.status" />
            <span v-if="item.target.isFlagged" class="inline-flex items-center gap-1 rounded-full bg-radar/15 text-xs px-3 py-0.5"
              ><AppIcon name="alert" class="h-3.5 w-3.5" />{{ t('admin.moderation.flagged') }}</span
            >
          </div>
          <dl class="grid grid-cols-1 sm:grid-cols-2 gap-x-6 gap-y-3 text-sm mb-5">
            <div v-if="item.target.ownerName">
              <dt class="text-sage">{{ t(item.target.type === 'User' ? 'admin.moderation.user' : 'admin.moderation.owner') }}</dt>
              <dd>
                <NuxtLink v-if="item.target.ownerId" :to="`/admin/users/${item.target.ownerId}`" class="underline hover:text-forest">{{
                  item.target.ownerName
                }}</NuxtLink>
              </dd>
            </div>
            <div v-if="item.target.createdAt">
              <dt class="text-sage">{{ t('admin.moderation.created') }}</dt>
              <dd>{{ dateTime(item.target.createdAt) }}</dd>
            </div>
            <div v-for="fact in visibleFacts" :key="fact.key" class="min-w-0">
              <dt class="text-sage">{{ t(`admin.fact.${fact.key}`) }}</dt>
              <dd class="break-words">{{ factValue(fact) }}</dd>
            </div>
          </dl>
          <p v-if="item.target.text" class="whitespace-pre-line break-words leading-relaxed border-t border-sand pt-4" data-test="target-text">
            {{ item.target.text }}
          </p>
          <div v-if="item.target.photos.length && item.target.type !== 'User'" class="grid grid-cols-3 sm:grid-cols-5 gap-2 mt-4">
            <a
              v-for="url in item.target.photos"
              :key="url"
              :href="url"
              target="_blank"
              rel="noopener noreferrer"
              class="block aspect-square rounded-xl overflow-hidden bg-sand"
            >
              <img :src="url" alt="" class="w-full h-full object-cover" />
            </a>
          </div>
          <p v-if="item.target.moderationNote" class="mt-4 text-sm border-l-4 border-sage pl-3">
            <span class="text-sage">{{ t(item.target.type === 'User' ? 'admin.users.block_reason' : 'admin.moderation.note') }}:</span>
            {{ item.target.moderationNote }}
          </p>
          <div class="flex flex-wrap gap-3 mt-5">
            <AppButton v-if="item.target.path && item.target.available" :href="item.target.path" target="_blank" rel="noopener" variant="secondary" size="sm">{{
              t('admin.moderation.open_public')
            }}</AppButton>
          </div>
        </section>

        <!-- complaints -->
        <section class="bg-almost-white rounded-3xl p-5 md:p-6 min-w-0">
          <h2 class="font-montserratMedium text-lg mb-3 flex items-center gap-2">
            <AppIcon name="flag" class="h-5 w-5 text-forest" />{{ t('admin.moderation.complaints', { count: item.complaints.length }) }}
          </h2>
          <p v-if="item.complaints.length === 0" class="text-sm text-sage">{{ t('admin.moderation.no_complaints') }}</p>
          <ul class="flex flex-col gap-3">
            <li v-for="complaint in item.complaints" :key="complaint.id" class="rounded-2xl border border-sand p-3 text-sm">
              <div class="flex items-center justify-between gap-2 mb-1">
                <span class="font-montserratMedium">{{ t(`report.reasons.${complaint.reason}`) }}</span>
                <AdminStatusBadge :status="complaint.status" />
              </div>
              <p v-if="complaint.comment" class="break-words mb-1">{{ complaint.comment }}</p>
              <p class="text-xs text-sage">{{ complaint.reporterName }} · {{ dateTime(complaint.createdAt) }}</p>
              <p v-if="complaint.decision" class="text-xs mt-1 border-l-2 border-sage pl-2">{{ decisionText(complaint.decision) }}</p>
            </li>
          </ul>
        </section>
      </div>

      <!-- SRS 3.2.21.3 step 3: the decision -->
      <section class="bg-almost-white rounded-3xl p-5 md:p-6 mt-4">
        <h2 class="font-montserratMedium text-lg mb-1">{{ t('admin.moderation.decision') }}</h2>
        <p class="text-sm text-sage mb-4">{{ t(item.allowedDecisions.length ? 'admin.moderation.decision_hint' : 'admin.moderation.no_decisions') }}</p>
        <div class="flex flex-col sm:flex-row sm:flex-wrap gap-3">
          <AppButton
            v-for="decision in item.allowedDecisions"
            :key="decision"
            :variant="decision === 'delete' ? 'danger' : decision === 'restore' ? 'primary' : 'secondary'"
            :disabled="lockedByOther"
            :data-test="`decision-${decision}`"
            @click="choose(decision)"
          >
            <AppIcon :name="DECISION_ICONS[decision]" />{{ t(`admin.decision.${decision}`) }}
          </AppButton>
          <AppButton v-if="item.target.type === 'User' && item.target.ownerId" :to="`/admin/users/${item.target.ownerId}`" variant="secondary">
            <AppIcon name="users" />{{ t('admin.moderation.open_user') }}
          </AppButton>
        </div>
      </section>

      <AdminReasonDialog
        :open="pending !== null"
        :title="pending ? t(`admin.decision.${pending}`) : ''"
        :message="pending ? t(`admin.decision_hint.${pending}`) : ''"
        :confirm-label="pending ? t(`admin.decision.${pending}`) : ''"
        :danger="pending === 'delete'"
        :reason-required="pending !== null && REASON_REQUIRED.includes(pending)"
        :busy="busy"
        @confirm="decide"
        @close="pending = null"
      />
    </template>
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import { REASON_REQUIRED, type ModeratedType, type ModerationDecision, type ModerationItem } from '~/types/admin';
import type { IconName } from '~/types/icon';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const { show } = useFlash();

// Utils
const { t, te, locale } = useI18n();
const decisionText = useDecisionText();
const route = useRoute();
const errorText = useApiErrorText();

// Constants
const DECISION_ICONS: Record<ModerationDecision, IconName> = {
  approve: 'check',
  hide: 'eye-off',
  delete: 'trash',
  request_changes: 'pencil',
  restore: 'eye',
};
const type = String(route.params.type) as ModeratedType;
const id = String(route.params.id);

// Data
const item = ref<ModerationItem | null>(null);
const loading = ref(true);
const problem = ref('');
const pending = ref<ModerationDecision | null>(null);
const busy = ref(false);

// Head (after the data it reads)
useHead({ title: computed(() => `${item.value?.target.label ?? t('admin.moderation.title')} - HelpRadar`) });

// Computed
const lockedByOther = computed(() => !!item.value?.lock && !item.value.lock.mine);
const visibleFacts = computed(() => (item.value?.target.facts ?? []).filter((fact) => fact.value !== ''));
const backTo = computed(() => {
  if (route.query.from === 'gatherings') return '/admin/gatherings';
  if (route.query.from === 'user' && item.value?.target.ownerId) return `/admin/users/${item.value.target.ownerId}`;
  return '/admin/moderation';
});
const backLabel = computed(() => {
  if (route.query.from === 'gatherings') return t('admin.gatherings.back');
  if (route.query.from === 'user' && item.value?.target.ownerId) return t('admin.users.back_to_card');
  return t('admin.moderation.back');
});

// Methods
/** a default category name is shown in the interface language (see useCategoryLabel) */
function translatedCategory(name: string) {
  for (let id = 1; id <= 50; id += 1) if (te(`category.${id}`) && t(`category.${id}`, {}, { locale: 'en' }) === name) return t(`category.${id}`);
  return name;
}
const localeTag = () => (locale.value === 'en' ? 'en-GB' : 'uk-UA');
const dateTime = (value: string) => new Date(value).toLocaleString(localeTag(), { dateStyle: 'medium', timeStyle: 'short' });
const time = (value: string) => new Date(value).toLocaleTimeString(localeTag(), { timeStyle: 'short' });
function factValue(fact: { key: string; value: string }) {
  if (fact.key === 'expires' || fact.key === 'sent') return dateTime(fact.value);
  if (fact.key === 'category') return translatedCategory(fact.value);
  if (fact.key === 'goal' || fact.key === 'collected') return `${new Intl.NumberFormat(localeTag()).format(Number(fact.value))} ₴`;
  if (fact.key === 'urgent') return t(fact.value === 'yes' ? 'yes' : 'no');
  if (fact.key === 'rating') return `★ ${fact.value}`;
  if (fact.key === 'type' && te(fact.value === 'HelpRequest' ? 'help_request' : 'help_offer'))
    return t(fact.value === 'HelpRequest' ? 'help_request' : 'help_offer');
  if (fact.key === 'role' && te(`admin.role.${fact.value}`)) return t(`admin.role.${fact.value}`);
  return fact.value;
}

async function load() {
  loading.value = true;
  problem.value = '';
  try {
    item.value = await admin.openItem(type, id);
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

function choose(decision: ModerationDecision) {
  pending.value = decision;
}

async function decide(reason: string) {
  const decision = pending.value;
  if (!decision || busy.value) return;
  busy.value = true;
  try {
    await admin.decide(type, id, decision, reason || undefined);
    show(t('admin.moderation.saved'));
    pending.value = null;
    await navigateTo(backTo.value);
  } catch (failure) {
    const apiError = toApiError(failure);
    show(
      apiError.code === 'MODERATION_LOCKED'
        ? t('admin.moderation.locked_other', { name: apiError.data.lockedBy ?? '', time: apiError.data.lockedUntil ? time(apiError.data.lockedUntil) : '' })
        : errorText(apiError, 'errors.SAVE_FAILED'),
      'alert'
    );
    pending.value = null;
    await load();
  } finally {
    busy.value = false;
  }
}

async function release() {
  try {
    await admin.releaseItem(type, id);
  } finally {
    await navigateTo(backTo.value);
  }
}

// Lifecycle
onMounted(load);
// leaving without a decision returns the item to the queue for the other administrators
onBeforeUnmount(() => {
  if (item.value?.lock?.mine && item.value.allowedDecisions.length) void admin.releaseItem(type, id).catch(() => undefined);
});
</script>
