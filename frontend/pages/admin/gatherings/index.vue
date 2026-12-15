<template>
  <AdminShell :title="t('admin.gatherings.title')" :subtitle="t('admin.gatherings.subtitle', { count: total })">
    <div class="flex flex-col md:flex-row md:flex-wrap gap-3 mb-6">
      <div class="relative flex-1 min-w-[16rem] max-w-xl">
        <label for="gatherings-search" class="sr-only">{{ t('admin.gatherings.search') }}</label>
        <AppIcon name="search" class="absolute left-4 top-1/2 -translate-y-1/2 h-5 w-5 text-sage" />
        <input
          id="gatherings-search"
          v-model="q"
          type="search"
          :placeholder="t('admin.gatherings.search')"
          class="w-full h-11 pl-11 pr-4 border-2 border-forest rounded-full bg-almost-white outline-none focus:ring-2 focus:ring-olive/40"
          data-test="gatherings-search"
        />
      </div>
      <AppSelect v-model="status" :options="statusOptions" :prefix="t('admin.gatherings.status')" data-test="gatherings-status" />
      <AppSelect v-model="sort" :options="sortOptions" :prefix="t('admin.gatherings.sort')" data-test="gatherings-sort" />
    </div>

    <p v-if="problem" class="mb-6 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && items.length === 0" />
    <p v-else-if="items.length === 0" class="bg-almost-white rounded-3xl p-10 text-center text-sage" data-test="gatherings-empty">
      {{ t('admin.gatherings.empty') }}
    </p>

    <div v-else class="bg-almost-white rounded-3xl overflow-hidden" :class="{ 'opacity-60': loading }">
      <table class="w-full text-sm">
        <thead class="hidden lg:table-header-group text-left text-sage border-b border-sand">
          <tr>
            <th scope="col" class="font-montserratRegular font-normal px-5 py-3">{{ t('admin.gatherings.name') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.gatherings.author') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.gatherings.status') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.gatherings.progress') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.gatherings.created') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.gatherings.complaints') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-5 py-3">{{ t('admin.gatherings.actions') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="item in items"
            :key="item.id"
            class="flex flex-wrap items-center gap-x-4 gap-y-2 px-5 py-4 lg:table-row lg:p-0 border-b border-sand last:border-0 hover:bg-sand/30 cursor-pointer"
            :data-test="`gathering-row-${item.id}`"
            @click="openModeration(item.id)"
          >
            <td class="order-1 flex-1 min-w-0 lg:table-cell lg:px-5 lg:py-3">
              <div class="flex flex-wrap items-center gap-2">
                <NuxtLink :to="`/admin/moderation/Gathering/${item.id}?from=gatherings`" class="font-montserratMedium hover:text-forest" @click.stop>{{
                  item.title
                }}</NuxtLink>
                <span v-if="item.flagged" class="inline-flex items-center gap-1 rounded-full bg-radar/15 text-charcoal text-xs px-2.5 py-0.5"
                  ><AppIcon name="alert" class="h-3.5 w-3.5" />{{ t('admin.moderation.flagged') }}</span
                >
              </div>
            </td>
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3 lg:whitespace-nowrap">
              <NuxtLink :to="`/admin/users/${item.authorId}`" class="underline hover:text-forest" @click.stop>{{ item.authorName }}</NuxtLink>
            </td>
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3"><AdminStatusBadge :status="item.status" /></td>
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3 whitespace-nowrap">{{ amount(item.collected) }} / {{ amount(item.goal) }} ₴</td>
            <td class="hidden lg:table-cell lg:px-3 lg:py-3 whitespace-nowrap">{{ date(item.createdAt) }}</td>
            <td class="order-2 self-start shrink-0 lg:table-cell lg:px-3 lg:py-3">
              <span :class="item.complaints ? 'text-red-800 font-montserratMedium' : 'text-sage'"
                ><span class="lg:hidden">{{ t('admin.gatherings.complaints') }}: </span>{{ item.complaints }}</span
              >
            </td>
            <td class="order-5 w-full lg:w-auto lg:table-cell lg:px-5 lg:py-3" @click.stop>
              <!-- both buttons take the width of the wider one; stacked in the desktop table, which has no room for them side by side -->
              <div class="grid grid-flow-col auto-cols-fr lg:grid-flow-row gap-2 w-full md:w-max md:ml-auto lg:ml-0">
                <AppButton
                  v-if="item.status === 'Active' || item.status === 'Closed'"
                  variant="secondary"
                  size="sm"
                  block
                  :data-test="`gathering-hide-${item.id}`"
                  @click="startAction(item, 'hide')"
                >
                  {{ t('admin.decision.hide') }}
                </AppButton>
                <AppButton
                  v-else-if="item.status === 'Hidden'"
                  size="sm"
                  block
                  :data-test="`gathering-restore-${item.id}`"
                  @click="startAction(item, 'restore')"
                >
                  {{ t('admin.decision.restore') }}
                </AppButton>
                <AppButton :to="`/admin/moderation/Gathering/${item.id}?from=gatherings`" variant="secondary" size="sm" block>
                  {{ t('admin.gatherings.view') }}
                </AppButton>
              </div>
            </td>
            <td class="order-3 basis-full h-0 lg:hidden" aria-hidden="true" />
          </tr>
        </tbody>
      </table>
    </div>

    <nav v-if="pages > 1" class="flex items-center justify-center gap-3 mt-6" :aria-label="t('admin.pagination')">
      <AppButton variant="secondary" size="sm" :disabled="page <= 1 || loading" @click="go(page - 1)">{{ t('previous') }}</AppButton>
      <span class="text-sm">{{ t('admin.page_of', { page, pages }) }}</span>
      <AppButton variant="secondary" size="sm" :disabled="page >= pages || loading" @click="go(page + 1)">{{ t('next') }}</AppButton>
    </nav>

    <AdminReasonDialog
      :open="pending !== null"
      :title="pending ? t(`admin.decision.${pending.decision}`) : ''"
      :message="pending ? t(`admin.decision_hint.${pending.decision}`) : ''"
      :confirm-label="pending ? t(`admin.decision.${pending.decision}`) : ''"
      :danger="pending?.decision === 'hide'"
      :ask-reason="pending?.decision === 'hide'"
      :reason-required="pending?.decision === 'hide'"
      :busy="busy"
      @confirm="confirmAction"
      @close="pending = null"
    />
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AdminGathering, GatheringStatusFilter } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const { show } = useFlash();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.gatherings.title')} - HelpRadar`) });

// Data
const q = ref('');
const status = ref<GatheringStatusFilter | ''>('');
const sort = ref<'date' | 'complaints'>('date');
const items = ref<AdminGathering[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const loading = ref(false);
const problem = ref('');
const pending = ref<{ item: AdminGathering; decision: 'hide' | 'restore' } | null>(null);
const busy = ref(false);
let timer: ReturnType<typeof setTimeout> | undefined;

// Computed
const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)));
const statusOptions = computed(() => [
  { value: '' as const, label: t('admin.gatherings.all_statuses') },
  ...(['Active', 'Closed', 'Hidden', 'Deleted'] as const).map((value) => ({ value, label: t(`admin.status.${value}`) })),
]);
const sortOptions = computed(() => [
  { value: 'date' as const, label: t('admin.moderation.sort_date') },
  { value: 'complaints' as const, label: t('admin.moderation.sort_complaints') },
]);

// Methods
const localeTag = () => (locale.value === 'en' ? 'en-GB' : 'uk-UA');
const date = (value: string) => new Date(value).toLocaleDateString(localeTag());
const time = (value: string) => new Date(value).toLocaleTimeString(localeTag(), { timeStyle: 'short' });
const amount = (value: number) => new Intl.NumberFormat(localeTag()).format(value);

async function openModeration(id: number) {
  await navigateTo(`/admin/moderation/Gathering/${id}?from=gatherings`);
}

function startAction(item: AdminGathering, decision: 'hide' | 'restore') {
  pending.value = { item, decision };
}

async function confirmAction(reason: string) {
  const current = pending.value;
  if (!current || busy.value) return;
  busy.value = true;
  try {
    await admin.decide('Gathering', current.item.id, current.decision, reason || undefined);
    show(t('admin.moderation.saved'));
    pending.value = null;
    await load();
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

async function load() {
  loading.value = true;
  problem.value = '';
  try {
    const result = await admin.gatherings({
      page: page.value,
      sort: sort.value,
      ...(q.value.trim() ? { q: q.value.trim() } : {}),
      ...(status.value ? { status: status.value } : {}),
    });
    items.value = result.items;
    total.value = result.total;
    pageSize.value = result.pageSize;
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
}

function go(next: number) {
  page.value = next;
  void load();
}

// Watchers
watch([status, sort], () => go(1));
watch(q, () => {
  clearTimeout(timer);
  timer = setTimeout(() => go(1), 300);
});

// Lifecycle
onMounted(load);
onBeforeUnmount(() => clearTimeout(timer));
</script>
