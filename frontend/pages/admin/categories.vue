<template>
  <AdminShell :title="t('admin.categories.title')" :subtitle="t('admin.categories.subtitle')">
    <form class="bg-almost-white rounded-3xl p-5 md:p-6 mb-4 flex flex-col md:flex-row gap-3 md:items-start" novalidate @submit.prevent="create">
      <fieldset class="flex-1 grid gap-3 md:grid-cols-2">
        <legend class="sr-only">{{ t('admin.categories.new') }}</legend>
        <div v-for="field in FIELDS" :key="field">
          <label :for="`category-new-${field}`" class="sr-only">{{ t(`admin.categories.new_${field === 'nameUk' ? 'uk' : 'en'}`) }}</label>
          <input
            :id="`category-new-${field}`"
            v-model="draft[field]"
            maxlength="50"
            :placeholder="t(`admin.categories.new_${field === 'nameUk' ? 'uk' : 'en'}`)"
            class="w-full h-11 px-4 border-2 rounded-full bg-almost-white outline-none focus:border-forest"
            :class="errors[field] ? 'border-radar' : 'border-sage'"
            :aria-invalid="!!errors[field]"
            :aria-describedby="`category-new-${field}-error`"
            :data-test="`category-new-${field}`"
          />
          <FieldError :id="`category-new-${field}-error`" :text="errors[field]" />
        </div>
      </fieldset>
      <AppButton type="submit" :loading="busy === 'create'" data-test="category-add"><AppIcon name="plus" />{{ t('admin.categories.add') }}</AppButton>
    </form>

    <div class="relative max-w-xl mb-4">
      <label for="categories-search" class="sr-only">{{ t('admin.categories.search') }}</label>
      <AppIcon name="search" class="absolute left-4 top-1/2 -translate-y-1/2 h-5 w-5 text-sage" />
      <input
        id="categories-search"
        v-model="query"
        type="search"
        maxlength="100"
        :placeholder="t('admin.categories.search')"
        class="w-full h-11 pl-11 pr-4 border-2 border-forest rounded-full bg-almost-white outline-none focus:ring-2 focus:ring-olive/40"
        data-test="categories-search"
      />
    </div>

    <p v-if="problem" class="mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-4 py-3" role="alert">{{ problem }}</p>
    <LoadingSpinner v-if="loading && items.length === 0" />
    <p v-else-if="items.length === 0" class="bg-almost-white rounded-3xl p-10 text-center text-sage">{{ t('admin.categories.empty') }}</p>
    <ul v-else class="bg-almost-white rounded-3xl divide-y divide-sand" :class="{ 'opacity-60': loading }">
      <li v-for="category in items" :key="category.id" class="flex flex-col md:flex-row md:items-center gap-3 px-5 py-4" :data-test="`category-${category.id}`">
        <template v-if="editing === category.id">
          <form class="flex-1 flex flex-col md:flex-row gap-3 md:items-start" novalidate @submit.prevent="rename(category.id)">
            <div class="flex-1 grid gap-3 md:grid-cols-2">
              <div v-for="field in FIELDS" :key="field">
                <label :for="`category-edit-${category.id}-${field}`" class="block text-xs text-sage mb-1">{{
                  t(`admin.categories.name_${field === 'nameUk' ? 'uk' : 'en'}`)
                }}</label>
                <input
                  :id="`category-edit-${category.id}-${field}`"
                  v-model="edit[field]"
                  maxlength="50"
                  class="w-full h-11 px-4 border-2 rounded-full outline-none focus:border-forest"
                  :class="editErrors[field] ? 'border-radar' : 'border-sage'"
                  :aria-invalid="!!editErrors[field]"
                  :data-test="`category-edit-${field}`"
                />
                <FieldError :text="editErrors[field]" />
              </div>
            </div>
            <div class="flex gap-2 md:mt-5">
              <AppButton type="submit" size="sm" :loading="busy === category.id" data-test="category-save">{{ t('saveUPPER') }}</AppButton>
              <AppButton variant="secondary" size="sm" @click="editing = null">{{ t('cancel') }}</AppButton>
            </div>
          </form>
        </template>
        <template v-else>
          <div class="flex-1 min-w-0">
            <p class="font-montserratMedium break-words">{{ categoryLabel(category) }}</p>
            <p class="text-xs text-sage">{{ t('admin.categories.usage', { announcements: category.announcements, gatherings: category.gatherings }) }}</p>
          </div>
          <div class="flex gap-2">
            <AppButton variant="secondary" size="sm" :data-test="`category-edit-${category.id}`" @click="startEdit(category)"
              ><AppIcon name="pencil" />{{ t('edit') }}</AppButton
            >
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
      <AppButton variant="secondary" size="sm" :disabled="page <= 1 || loading" @click="go(page - 1)">{{ t('previous') }}</AppButton>
      <span class="text-sm">{{ t('admin.page_of', { page, pages }) }}</span>
      <AppButton variant="secondary" size="sm" :disabled="page >= pages || loading" @click="go(page + 1)">{{ t('next') }}</AppButton>
    </nav>

    <ModalAsk
      :is-open="removing !== null"
      :title="t('admin.categories.delete_title')"
      :message="removing ? t('admin.categories.delete_confirm', { name: categoryLabel(removing) }) : ''"
      @confirm="remove"
      @close="removing = null"
    />
  </AdminShell>
</template>

<script setup lang="ts">
// Imports
import type { AdminCategory, CategoryNames } from '~/types/admin';

definePageMeta({ middleware: 'admin' });

// Composables
const admin = useAdmin();
const { show } = useFlash();
const categoryLabel = useCategoryLabel();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
const fieldText = useFieldErrorText();
useHead({ title: computed(() => `${t('admin.categories.title')} - HelpRadar`) });

// Constants
const FIELDS = ['nameUk', 'name'] as const satisfies ReadonlyArray<keyof CategoryNames>;
const emptyNames = (): CategoryNames => ({ nameUk: '', name: '' });
const noErrors = (): Record<keyof CategoryNames, string> => ({ nameUk: '', name: '' });

// Data
const items = ref<AdminCategory[]>([]);
const total = ref(0);
const page = ref(1);
const pageSize = ref(20);
const loading = ref(true);
const problem = ref('');
const query = ref('');
const draft = ref(emptyNames());
const errors = ref(noErrors());
const editing = ref<number | null>(null);
const edit = ref(emptyNames());
const editErrors = ref(noErrors());
const removing = ref<AdminCategory | null>(null);
const busy = ref<number | 'create' | null>(null);
let timer: ReturnType<typeof setTimeout> | undefined;

// Computed
const pages = computed(() => Math.max(1, Math.ceil(total.value / pageSize.value)));

// Methods
async function load() {
  loading.value = true;
  problem.value = '';
  try {
    const result = await admin.categories({ page: page.value, ...(query.value.trim() ? { q: query.value.trim() } : {}) });
    // after a deletion the last page may become empty
    if (result.items.length === 0 && page.value > 1) {
      page.value -= 1;
      return await load();
    }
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

/** SRS 3.2.23.2: 2 to 50 characters in each language */
function check(names: CategoryNames) {
  const result = noErrors();
  for (const field of FIELDS) {
    const length = names[field].trim().replace(/\s+/g, ' ').length;
    if (length < 2 || length > 50) result[field] = t('errors.CATEGORY_NAME_INVALID');
  }
  return result;
}
const trimmed = (names: CategoryNames): CategoryNames => ({ nameUk: names.nameUk.trim(), name: names.name.trim() });
/** a taken name is reported on its own field; anything else under the Ukrainian one */
function serverErrors(failure: unknown) {
  const error = toApiError(failure);
  const result = noErrors();
  const fields = FIELDS.filter((field) => error.fields?.[field]);
  if (fields.length) for (const field of fields) result[field] = fieldText(error.fields[field]?.code, errorText(error));
  else result.nameUk = errorText(error, 'errors.SAVE_FAILED');
  return result;
}

async function create() {
  errors.value = check(draft.value);
  if (errors.value.nameUk || errors.value.name) return;
  busy.value = 'create';
  try {
    await admin.createCategory(trimmed(draft.value));
    draft.value = emptyNames();
    show(t('admin.categories.created'));
    await load();
  } catch (failure) {
    errors.value = serverErrors(failure);
  } finally {
    busy.value = null;
  }
}
function startEdit(category: AdminCategory) {
  editing.value = category.id;
  edit.value = { nameUk: category.nameUk, name: category.name };
  editErrors.value = noErrors();
}
async function rename(id: number) {
  editErrors.value = check(edit.value);
  if (editErrors.value.nameUk || editErrors.value.name) return;
  busy.value = id;
  try {
    const saved = await admin.renameCategory(id, trimmed(edit.value));
    items.value = items.value.map((category) => (category.id === id ? { ...category, ...saved } : category));
    editing.value = null;
    show(t('changes_saved'));
  } catch (failure) {
    editErrors.value = serverErrors(failure);
  } finally {
    busy.value = null;
  }
}
async function remove() {
  const category = removing.value;
  removing.value = null;
  if (!category) return;
  try {
    await admin.deleteCategory(category.id);
    show(t('admin.categories.deleted'));
    await load();
  } catch (failure) {
    show(errorText(toApiError(failure), 'errors.SAVE_FAILED'), 'alert');
  }
}

// Watchers
// an error goes away as soon as its field is changed
for (const field of FIELDS) {
  watch(
    () => draft.value[field],
    () => (errors.value[field] = '')
  );
  watch(
    () => edit.value[field],
    () => (editErrors.value[field] = '')
  );
}
// the search waits for a short pause in typing
watch(query, () => {
  clearTimeout(timer);
  timer = setTimeout(() => go(1), 300);
});

// Lifecycle
onMounted(load);
onBeforeUnmount(() => clearTimeout(timer));
</script>
