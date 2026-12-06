<template>
  <AdminShell :title="t('admin.categories.title')" :subtitle="t('admin.categories.subtitle')">
    <form class="bg-almost-white rounded-3xl p-5 md:p-6 mb-4 flex flex-col sm:flex-row gap-3 sm:items-start" novalidate @submit.prevent="create">
      <div class="flex-1">
        <label for="category-new" class="sr-only">{{ t('admin.categories.new') }}</label>
        <input
          id="category-new"
          v-model="name"
          maxlength="50"
          :placeholder="t('admin.categories.new')"
          class="w-full h-11 px-4 border-2 rounded-full bg-almost-white outline-none focus:border-forest"
          :class="error ? 'border-radar' : 'border-sage'"
          :aria-invalid="!!error"
          aria-describedby="category-new-error"
          data-test="category-new"
        />
        <FieldError id="category-new-error" :text="error" />
      </div>
      <AppButton type="submit" :loading="busy === 'create'" data-test="category-add"><AppIcon name="plus" />{{ t('admin.categories.add') }}</AppButton>
    </form>

    <div class="relative max-w-xl mb-4">
      <label for="categories-search" class="sr-only">{{ t('admin.categories.search') }}</label>
      <AppIcon name="search" class="absolute left-4 top-1/2 -translate-y-1/2 h-5 w-5 text-sage" />
      <input
        id="categories-search"
        v-model="query"
        type="search"
        :placeholder="t('admin.categories.search')"
        class="w-full h-11 pl-11 pr-4 border-2 border-forest rounded-full bg-almost-white outline-none focus:ring-2 focus:ring-olive/40"
        data-test="categories-search"
      />
    </div>

    <p v-if="problem" class="mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading" />
    <p v-else-if="filtered.length === 0" class="bg-almost-white rounded-3xl p-10 text-center text-sage">{{ t('admin.categories.empty') }}</p>
    <ul v-else class="bg-almost-white rounded-3xl divide-y divide-sand">
      <li
        v-for="category in visible"
        :key="category.id"
        class="flex flex-col md:flex-row md:items-center gap-3 px-5 py-4"
        :data-test="`category-${category.id}`"
      >
        <template v-if="editing === category.id">
          <form class="flex-1 flex flex-col sm:flex-row gap-3" novalidate @submit.prevent="rename(category.id)">
            <div class="flex-1">
              <label :for="`category-edit-${category.id}`" class="sr-only">{{ t('admin.categories.name') }}</label>
              <input
                :id="`category-edit-${category.id}`"
                v-model="editName"
                maxlength="50"
                class="w-full h-11 px-4 border-2 rounded-full outline-none focus:border-forest"
                :class="editError ? 'border-radar' : 'border-sage'"
                :aria-invalid="!!editError"
              />
              <FieldError :text="editError" />
            </div>
            <div class="flex gap-2">
              <AppButton type="submit" size="sm" :loading="busy === category.id">{{ t('saveUPPER') }}</AppButton>
              <AppButton variant="secondary" size="sm" @click="editing = null">{{ t('cancel') }}</AppButton>
            </div>
          </form>
        </template>
        <template v-else>
          <div class="flex-1 min-w-0">
            <p class="font-montserratMedium break-words">{{ categoryLabel(category) }}</p>
            <p class="text-xs text-sage">
              <span v-if="categoryLabel(category) !== category.name">{{ category.name }} · </span
              >{{ t('admin.categories.usage', { announcements: category.announcements, gatherings: category.gatherings }) }}
            </p>
          </div>
          <div class="flex gap-2">
            <AppButton variant="secondary" size="sm" @click="startEdit(category)"><AppIcon name="pencil" />{{ t('edit') }}</AppButton>
            <AppButton
              variant="danger"
              size="sm"
              :disabled="category.announcements + category.gatherings > 0"
              :title="category.announcements + category.gatherings > 0 ? t('errors.CATEGORY_IN_USE') : undefined"
              @click="removing = category"
              ><AppIcon name="trash" />{{ t('delete') }}</AppButton
            >
          </div>
        </template>
      </li>
    </ul>

    <nav v-if="pages > 1" class="flex items-center justify-center gap-3 mt-6" :aria-label="t('admin.pagination')">
      <AppButton variant="secondary" size="sm" :disabled="page <= 1" @click="page -= 1">{{ t('previous') }}</AppButton>
      <span class="text-sm">{{ t('admin.page_of', { page, pages }) }}</span>
      <AppButton variant="secondary" size="sm" :disabled="page >= pages" @click="page += 1">{{ t('next') }}</AppButton>
    </nav>

    <ModalAsk
      :is-open="removing !== null"
      :title="t('admin.categories.delete_title')"
      :message="removing ? t('admin.categories.delete_confirm', { name: removing.name }) : ''"
      @confirm="remove"
      @close="removing = null"
    />
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AdminCategory } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const { show } = useFlash();
const categoryLabel = useCategoryLabel();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => `${t('admin.categories.title')} - HelpRadar`) });

// Data
const items = ref<AdminCategory[]>([]);
const loading = ref(true);
const problem = ref('');
const name = ref('');
const error = ref('');
const editing = ref<number | null>(null);
const editName = ref('');
const editError = ref('');
const removing = ref<AdminCategory | null>(null);
const busy = ref<number | 'create' | null>(null);
const query = ref('');
const page = ref(1);

// Constants
const PAGE_SIZE = 20;

// Computed
/** search in both the shown (translated) and the stored name */
const filtered = computed(() => {
  const text = query.value.trim().toLocaleLowerCase('uk');
  if (!text) return items.value;
  return items.value.filter((category) => `${categoryLabel(category)} ${category.name}`.toLocaleLowerCase('uk').includes(text));
});
const pages = computed(() => Math.max(1, Math.ceil(filtered.value.length / PAGE_SIZE)));
const visible = computed(() => filtered.value.slice((page.value - 1) * PAGE_SIZE, page.value * PAGE_SIZE));

// Watchers
watch(query, () => (page.value = 1));
// after a deletion the last page may become empty
watch(pages, (count) => {
  if (page.value > count) page.value = count;
});

// Methods
/** SRS 3.2.23.2: 2 to 50 characters */
function check(value: string) {
  const text = value.trim().replace(/\s+/g, ' ');
  return text.length >= 2 && text.length <= 50 ? '' : t('errors.CATEGORY_NAME_INVALID');
}
async function create() {
  error.value = check(name.value);
  if (error.value) return;
  busy.value = 'create';
  try {
    items.value = await admin.createCategory(name.value.trim());
    name.value = '';
    show(t('admin.categories.created'));
  } catch (failure) {
    error.value = errorText(toApiError(failure), 'errors.SAVE_FAILED');
  } finally {
    busy.value = null;
  }
}
function startEdit(category: AdminCategory) {
  editing.value = category.id;
  editName.value = category.name;
  editError.value = '';
}
async function rename(id: number) {
  editError.value = check(editName.value);
  if (editError.value) return;
  busy.value = id;
  try {
    items.value = await admin.renameCategory(id, editName.value.trim());
    editing.value = null;
    show(t('changes_saved'));
  } catch (failure) {
    editError.value = errorText(toApiError(failure), 'errors.SAVE_FAILED');
  } finally {
    busy.value = null;
  }
}
async function remove() {
  const category = removing.value;
  removing.value = null;
  if (!category) return;
  try {
    items.value = await admin.deleteCategory(category.id);
    show(t('admin.categories.deleted'));
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  }
}

// Lifecycle
onMounted(async () => {
  try {
    items.value = await admin.categories();
  } catch (failure) {
    problem.value = errorText(toApiError(failure), 'errors.SERVER_ERROR');
  } finally {
    loading.value = false;
  }
});
</script>
