<template>
  <AdminShell :title="t('admin.users.title')" :subtitle="t('admin.users.subtitle', { count: total })">
    <div class="flex flex-col md:flex-row md:flex-wrap gap-3 mb-6">
      <div class="relative flex-1 min-w-[16rem] max-w-xl">
        <label for="users-search" class="sr-only">{{ t('admin.users.search') }}</label>
        <AppIcon name="search" class="absolute left-4 top-1/2 -translate-y-1/2 h-5 w-5 text-sage" />
        <input
          id="users-search"
          v-model="q"
          type="search"
          :placeholder="t('admin.users.search')"
          class="w-full h-11 pl-11 pr-4 border-2 border-forest rounded-full bg-almost-white outline-none focus:ring-2 focus:ring-olive/40"
          data-test="users-search"
        />
      </div>
      <AppSelect v-model="role" :options="roleOptions" :prefix="t('admin.users.role')" data-test="users-role" />
      <AppSelect v-model="status" :options="statusOptions" :prefix="t('admin.users.status')" data-test="users-status" />
    </div>

    <p v-if="problem" class="mb-6 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && items.length === 0" />
    <p v-else-if="items.length === 0" class="bg-almost-white rounded-3xl p-10 text-center text-sage">{{ t('admin.users.empty') }}</p>

    <div v-else class="bg-almost-white rounded-3xl overflow-hidden" :class="{ 'opacity-60': loading }">
      <!-- a table on wide screens, stacked rows on narrow ones -->
      <table class="w-full text-sm">
        <thead class="hidden lg:table-header-group text-left text-sage border-b border-sand">
          <tr>
            <th scope="col" class="font-montserratRegular font-normal px-5 py-3">{{ t('admin.users.name') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.users.role') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.users.status') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3">{{ t('admin.users.registered') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-3 py-3 text-right">{{ t('admin.users.rating') }}</th>
            <th scope="col" class="font-montserratRegular font-normal px-5 py-3 text-right">{{ t('admin.users.complaints') }}</th>
          </tr>
        </thead>
        <tbody>
          <tr
            v-for="user in items"
            :key="user.id"
            class="flex flex-wrap items-center gap-x-4 gap-y-2 px-5 py-4 lg:table-row lg:p-0 border-b border-sand last:border-0 hover:bg-sand/30 cursor-pointer"
            :data-test="`user-row-${user.id}`"
            @click="open(user.id)"
          >
            <!-- on narrow screens: name and complaints in the first line, role, status and rating in the second -->
            <td class="order-1 flex-1 min-w-0 lg:table-cell lg:px-5 lg:py-3">
              <NuxtLink :to="`/admin/users/${user.id}`" class="font-montserratMedium hover:text-forest" @click.stop>{{ user.name }}</NuxtLink>
              <p class="text-sage break-all">{{ user.email }}</p>
            </td>
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3">{{ t(`admin.role.${user.role}`) }}</td>
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3"><AdminStatusBadge :status="user.status" /></td>
            <td class="hidden lg:table-cell lg:px-3 lg:py-3 whitespace-nowrap">{{ date(user.registeredAt) }}</td>
            <!-- the empty rating cell is kept in the desktop table so the columns stay in place -->
            <td class="order-4 lg:table-cell lg:px-3 lg:py-3 lg:text-right" :class="{ hidden: user.rating === null }">
              {{ user.rating !== null ? `★ ${user.rating.toFixed(1)}` : '' }}
            </td>
            <td class="order-2 self-start shrink-0 lg:table-cell lg:px-5 lg:py-3 lg:text-right">
              <span :class="user.complaintsCount ? 'text-red-800 font-montserratMedium' : 'text-sage'"
                ><span class="lg:hidden">{{ t('admin.users.complaints') }}: </span>{{ user.complaintsCount }}</span
              >
            </td>
            <!-- line break of the narrow layout; not part of the desktop table -->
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
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AdminUser, UserStatusFilter } from '~/types/admin';
import type { UserRole } from '~/composables/useAuth';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();

// Utils
const { t, locale } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.users.title')} - HelpRadar`) });

// Data
const q = ref('');
const role = ref<UserRole | ''>('');
const status = ref<UserStatusFilter | ''>('');
const items = ref<AdminUser[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const loading = ref(false);
const problem = ref('');
let timer: ReturnType<typeof setTimeout> | undefined;

// Computed
const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)));
const roleOptions = computed(() => [
  { value: '' as const, label: t('admin.users.all_roles') },
  ...(['volunteer', 'person_in_need', 'administrator', 'guest'] as const).map((value) => ({ value, label: t(`admin.role.${value}`) })),
]);
const statusOptions = computed(() => [
  { value: '' as const, label: t('admin.users.all_statuses') },
  ...(['active', 'unverified', 'blocked', 'deleted'] as const).map((value) => ({ value, label: t(`admin.user_filter.${value}`) })),
]);

// Methods
const date = (value: string) => new Date(value).toLocaleDateString(locale.value === 'en' ? 'en-GB' : 'uk-UA');
async function open(id: number) {
  await navigateTo(`/admin/users/${id}`);
}

async function load() {
  loading.value = true;
  problem.value = '';
  try {
    const result = await admin.users({
      page: page.value,
      ...(q.value.trim() ? { q: q.value.trim() } : {}),
      ...(role.value ? { role: role.value } : {}),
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
watch([role, status], () => go(1));
// the search waits for a short pause in typing
watch(q, () => {
  clearTimeout(timer);
  timer = setTimeout(() => go(1), 300);
});

// Lifecycle
onMounted(load);
onBeforeUnmount(() => clearTimeout(timer));
</script>
