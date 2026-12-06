<template>
  <AdminShell :title="t('admin.audit.title')" :subtitle="t('admin.audit.subtitle')">
    <div class="mb-6">
      <AppSelect v-model="action" :options="actionOptions" :prefix="t('admin.audit.action')" data-test="audit-action" />
    </div>
    <p v-if="problem" class="mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && items.length === 0" />
    <p v-else-if="items.length === 0" class="bg-almost-white rounded-3xl p-10 text-center text-sage">{{ t('admin.audit.empty') }}</p>
    <ol v-else class="bg-almost-white rounded-3xl divide-y divide-sand">
      <li v-for="entry in items" :key="entry.id" class="flex flex-col md:flex-row gap-2 md:gap-5 px-5 py-4 text-sm" data-test="audit-entry">
        <time :datetime="entry.createdAt" class="text-sage md:w-40 shrink-0">{{ dateTime(entry.createdAt) }}</time>
        <div class="min-w-0 flex-1">
          <p>
            <span class="font-montserratMedium">{{ entry.adminName }}</span> · {{ actionLabel(entry.action) }}
            <template v-if="entry.targetLabel">
              ·
              <NuxtLink v-if="targetLink(entry)" :to="targetLink(entry)!" class="underline hover:text-forest">{{ entry.targetLabel }}</NuxtLink>
              <span v-else>{{ entry.targetLabel }}</span>
            </template>
          </p>
          <p v-if="entry.reason" class="text-sage mt-0.5 break-words">{{ t('admin.reason') }}: {{ entry.reason }}</p>
        </div>
      </li>
    </ol>
    <div v-if="hasMore" class="flex justify-center mt-6">
      <AppButton variant="secondary" :loading="loading" @click="load(false)">{{ t('show_more') }}</AppButton>
    </div>
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AuditEntry } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();

// Utils
const { t, te, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.audit.title')} - HelpRadar`) });

// Constants
const ACTIONS = [
  'moderation_approve',
  'moderation_hide',
  'moderation_delete',
  'moderation_request_changes',
  'moderation_restore',
  'user_block',
  'user_unblock',
  'user_grant_admin',
  'user_revoke_admin',
  'user_delete',
  'category_create',
  'category_update',
  'category_delete',
  'two_factor_enabled',
];

// Data
const action = ref('');
const items = ref<AuditEntry[]>([]);
const page = ref(1);
const hasMore = ref(false);
const loading = ref(false);
const problem = ref('');

// Computed
const actionOptions = computed(() => [{ value: '', label: t('admin.audit.all') }, ...ACTIONS.map((value) => ({ value, label: actionLabel(value) }))]);

// Methods
const dateTime = (value: string) => new Date(value).toLocaleString(locale.value === 'en' ? 'en-GB' : 'uk-UA', { dateStyle: 'short', timeStyle: 'short' });
const actionLabel = (value: string) => (te(`admin.audit.actions.${value}`) ? t(`admin.audit.actions.${value}`) : value);
function targetLink(entry: AuditEntry) {
  if (!entry.targetId) return null;
  if (entry.targetType === 'User') return `/admin/users/${entry.targetId}`;
  if (['Announcement', 'Gathering', 'Comment', 'Message'].includes(entry.targetType)) return `/admin/moderation/${entry.targetType}/${entry.targetId}`;
  if (entry.targetType === 'Category') return '/admin/categories';
  return null;
}
async function load(fresh = true) {
  loading.value = true;
  problem.value = '';
  try {
    const next = fresh ? 1 : page.value + 1;
    const result = await admin.audit({ page: next, ...(action.value ? { action: action.value } : {}) });
    items.value = fresh ? result.items : [...items.value, ...result.items];
    hasMore.value = result.hasMore;
    page.value = next;
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

// Watchers
watch(action, () => load());

// Lifecycle
onMounted(() => load());
</script>
