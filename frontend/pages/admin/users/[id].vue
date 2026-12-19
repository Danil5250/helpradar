<template>
  <AdminShell :title="card?.user.name || t('admin.users.title')" back-to="/admin/users" :back-label="t('admin.users.back')">
    <LoadingSpinner v-if="loading" />
    <p v-else-if="problem" class="border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>

    <template v-else-if="card">
      <div class="grid grid-cols-1 xl:grid-cols-3 gap-4">
        <!-- profile and actions -->
        <section class="bg-almost-white rounded-3xl p-5 md:p-7 min-w-0">
          <div class="flex items-center gap-4 mb-5">
            <img :src="card.user.avatarUrl" alt="" class="w-16 h-16 rounded-full object-cover bg-sand" />
            <div class="min-w-0">
              <p class="font-montserratMedium text-lg break-words">{{ card.user.name }}</p>
              <p class="text-sm text-sage break-all">{{ card.user.email }}</p>
            </div>
          </div>
          <div class="flex flex-wrap gap-2 mb-5">
            <AdminStatusBadge :status="card.user.status" />
            <span class="rounded-full bg-sand text-xs px-3 py-0.5">{{ t(`admin.role.${card.user.role}`) }}</span>
          </div>
          <dl class="grid grid-cols-2 gap-x-4 gap-y-3 text-sm">
            <div>
              <dt class="text-sage">{{ t('admin.users.registered') }}</dt>
              <dd>{{ date(card.user.registeredAt) }}</dd>
            </div>
            <div v-if="card.user.city">
              <dt class="text-sage">{{ t('admin.fact.city') }}</dt>
              <dd>{{ card.user.city }}</dd>
            </div>
            <div v-if="card.user.phoneNumber">
              <dt class="text-sage">{{ t('admin.users.phone') }}</dt>
              <dd>{{ card.user.phoneNumber }}</dd>
            </div>
            <div v-if="card.user.rating !== null">
              <dt class="text-sage">{{ t('admin.users.rating') }}</dt>
              <dd>★ {{ card.user.rating.toFixed(1) }}</dd>
            </div>
            <div>
              <dt class="text-sage">{{ t('admin.users.complaints') }}</dt>
              <dd>{{ card.user.complaintsCount }}</dd>
            </div>
            <div>
              <dt class="text-sage">{{ t('admin.users.filed') }}</dt>
              <dd>{{ card.user.complaintsFiled }}</dd>
            </div>
          </dl>
          <p v-if="card.user.status === 'Blocked'" class="mt-5 rounded-2xl bg-red-50 text-red-900 text-sm px-4 py-3" data-test="block-info">
            {{ card.user.blockedPermanently ? t('admin.users.blocked_forever') : t('admin.users.blocked_until', { date: date(card.user.blockedUntil!) }) }}
            <br />{{ t('admin.users.block_reason') }}: {{ card.user.blockReason }}
          </p>

          <!-- SRS 3.2.22.3: actions; none for the own account or a deleted one -->
          <div v-if="!isSelf && card.user.status !== 'Deleted'" class="flex flex-col gap-3 mt-6">
            <template v-if="card.user.role !== 'administrator'">
              <AppButton v-if="card.user.status === 'Blocked'" block :loading="busy" data-test="user-unblock" @click="dialog = 'unblock'">{{
                t('admin.users.unblock')
              }}</AppButton>
              <AppButton v-else variant="danger" block data-test="user-block" @click="dialog = 'block'"
                ><AppIcon name="lock" />{{ t('admin.users.block') }}</AppButton
              >
              <AppButton v-if="card.user.status === 'Active'" variant="secondary" block data-test="user-grant" @click="dialog = 'grant'"
                ><AppIcon name="shield" />{{ t('admin.users.grant') }}</AppButton
              >
              <AppButton variant="danger" block data-test="user-delete" @click="dialog = 'delete'"
                ><AppIcon name="trash" />{{ t('admin.users.delete') }}</AppButton
              >
            </template>
            <AppButton v-else variant="secondary" block data-test="user-revoke" @click="dialog = 'revoke'"
              ><AppIcon name="shield" />{{ t('admin.users.revoke') }}</AppButton
            >
          </div>
          <p v-else-if="isSelf" class="mt-6 text-sm text-sage">{{ t('admin.users.self') }}</p>
        </section>

        <!-- content and complaints -->
        <div class="xl:col-span-2 flex flex-col gap-4 min-w-0">
          <section class="bg-almost-white rounded-3xl p-5 md:p-6">
            <h2 class="font-montserratMedium text-lg mb-3">{{ t('admin.users.announcements', { count: card.announcements.length }) }}</h2>
            <p v-if="!card.announcements.length" class="text-sm text-sage">{{ t('admin.users.nothing') }}</p>
            <ul class="divide-y divide-sand">
              <li v-for="a in card.announcements" :key="a.id" class="flex flex-wrap items-center gap-3 py-2 text-sm">
                <NuxtLink :to="`/main/announcement/${a.id}`" class="flex-1 min-w-0 truncate underline hover:text-forest">{{ a.title }}</NuxtLink>
                <AdminStatusBadge :status="a.status" />
                <span class="text-sage">{{ date(a.createdAt) }}</span>
                <NuxtLink
                  :to="`/admin/moderation/Announcement/${a.id}?from=user`"
                  class="text-sm underline text-forest hover:text-forest-dark"
                  :data-test="`user-announcement-moderate-${a.id}`"
                  >{{ t('admin.users.open_item') }}</NuxtLink
                >
              </li>
            </ul>
          </section>
          <section class="bg-almost-white rounded-3xl p-5 md:p-6">
            <h2 class="font-montserratMedium text-lg mb-3">{{ t('admin.users.gatherings', { count: card.gatherings.length }) }}</h2>
            <p v-if="!card.gatherings.length" class="text-sm text-sage">{{ t('admin.users.nothing') }}</p>
            <ul class="divide-y divide-sand">
              <li v-for="g in card.gatherings" :key="g.id" class="flex flex-wrap items-center gap-3 py-2 text-sm">
                <NuxtLink :to="`/gatherings/${g.id}`" class="flex-1 min-w-0 truncate underline hover:text-forest">{{ g.title }}</NuxtLink>
                <AdminStatusBadge :status="g.status" />
                <span class="text-sage">{{ date(g.createdAt) }}</span>
                <NuxtLink
                  :to="`/admin/moderation/Gathering/${g.id}?from=user`"
                  class="text-sm underline text-forest hover:text-forest-dark"
                  :data-test="`user-gathering-moderate-${g.id}`"
                  >{{ t('admin.users.open_item') }}</NuxtLink
                >
              </li>
            </ul>
          </section>
          <section class="bg-almost-white rounded-3xl p-5 md:p-6">
            <h2 class="font-montserratMedium text-lg mb-3">{{ t('admin.users.complaint_history') }}</h2>
            <p v-if="!card.complaints.length" class="text-sm text-sage">{{ t('admin.moderation.no_complaints') }}</p>
            <ul class="flex flex-col gap-3">
              <li v-for="c in card.complaints" :key="c.id" class="rounded-2xl border border-sand p-4 text-base">
                <div class="flex flex-wrap items-center gap-2 mb-1.5">
                  <span class="font-montserratMedium">{{ t(`report.reasons.${c.reason}`) }}</span>
                  <span class="text-sm text-sage">· {{ t(`admin.type.${c.targetType}`) }}</span>
                  <AdminStatusBadge :status="c.status" class="ml-auto" />
                </div>
                <p v-if="c.comment" class="break-words">{{ c.comment }}</p>
                <p class="text-sm text-sage mt-1.5">{{ c.reporterName }} · {{ date(c.createdAt) }}</p>
                <p v-if="c.decision" class="text-sm mt-2 border-l-2 border-sage pl-2.5">{{ decisionText(c.decision) }}</p>
                <NuxtLink
                  :to="`/admin/moderation/${c.targetType}/${c.targetId}`"
                  class="inline-block mt-2 text-sm font-montserratMedium underline text-forest hover:text-forest-dark"
                  >{{ t('admin.users.open_item') }}</NuxtLink
                >
              </li>
            </ul>
          </section>
        </div>
      </div>

      <AdminReasonDialog
        :open="dialog !== null"
        :title="dialog ? t(`admin.users.dialog.${dialog}.title`) : ''"
        :message="dialog ? t(`admin.users.dialog.${dialog}.message`, { name: card.user.name }) : ''"
        :confirm-label="dialog ? t(`admin.users.dialog.${dialog}.confirm`) : ''"
        :danger="dialog === 'block' || dialog === 'delete'"
        :ask-reason="dialog === 'block' || dialog === 'delete'"
        :busy="busy"
        @confirm="confirm"
        @close="dialog = null"
      >
        <fieldset v-if="dialog === 'block'" class="mb-4">
          <legend class="font-montserratMedium mb-2">{{ t('admin.users.duration') }}*</legend>
          <div class="flex flex-wrap gap-2">
            <label
              v-for="option in DURATIONS"
              :key="option"
              class="cursor-pointer rounded-full border-2 px-4 py-1.5 text-sm transition has-[:focus-visible]:ring-2 has-[:focus-visible]:ring-olive/60"
              :class="duration === option ? 'bg-forest border-forest text-almost-white' : 'border-sage hover:border-olive'"
            >
              <input v-model="duration" type="radio" name="block-duration" :value="option" class="sr-only" />{{ t(`admin.users.durations.${option}`) }}
            </label>
          </div>
        </fieldset>
      </AdminReasonDialog>
    </template>
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AdminUserCard, BlockDuration } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const { user: me } = useAuth();
const { show } = useFlash();

// Utils
const { t, locale } = useI18n();
const decisionText = useDecisionText();
const route = useRoute();
const errorText = useApiErrorText();

// Constants
type Dialog = 'block' | 'unblock' | 'grant' | 'revoke' | 'delete';
const DURATIONS: BlockDuration[] = ['1', '7', '30', 'permanent'];
const id = Number(route.params.id);

// Data
const card = ref<AdminUserCard | null>(null);
const loading = ref(true);
const problem = ref('');
const dialog = ref<Dialog | null>(null);
const duration = ref<BlockDuration>('7');
const busy = ref(false);

// Head (after the data it reads)
useHead({ title: computed(() => `${card.value?.user.name ?? t('admin.users.title')} - HelpRadar`) });

// Computed
const isSelf = computed(() => me.value?.id === id);

// Methods
const date = (value: string) => new Date(value).toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA');

async function load() {
  loading.value = true;
  try {
    card.value = await admin.user(id);
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

async function confirm(reason: string) {
  const action = dialog.value;
  if (!action || busy.value) return;
  busy.value = true;
  try {
    if (action === 'block') card.value = await admin.block(id, duration.value, reason);
    if (action === 'unblock') card.value = await admin.unblock(id);
    if (action === 'grant') card.value = await admin.setAdmin(id, true);
    if (action === 'revoke') card.value = await admin.setAdmin(id, false);
    if (action === 'delete') card.value = await admin.deleteUser(id, reason);
    show(t(`admin.users.done.${action}`));
    dialog.value = null;
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  } finally {
    busy.value = false;
  }
}

// Lifecycle
onMounted(load);
</script>
