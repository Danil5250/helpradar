<template>
  <form class="max-w-3xl mx-auto" novalidate @submit.prevent="submit">
    <h1 class="text-h3 xl:text-h2 font-kharkiv text-center mb-6">{{ t(initial ? 'gathering.edit' : 'gathering.create') }}</h1>
    <p class="mb-6 border-l-8 border-radar bg-almost-white rounded-r-2xl px-4 py-3 font-montserratMedium" role="note">{{ t('gathering.jar_note') }}</p>
    <div v-for="field in textFields" :key="field.name" class="w-full flex flex-col mb-4">
      <label :for="`gathering-${field.name}`" class="mb-2">{{ t(field.label) }}*</label>
      <component
        :is="field.rows ? 'textarea' : 'input'"
        :id="`gathering-${field.name}`"
        :value="values[field.name]"
        :rows="field.rows"
        :maxlength="field.max"
        :class="[inputClass, { 'border-radar': errors[field.name], 'resize-none': field.rows }]"
        :aria-invalid="!!errors[field.name]"
        :aria-describedby="`gathering-${field.name}-error`"
        :data-test="`gathering-${field.name}`"
        @input="values[field.name] = ($event.target as HTMLInputElement).value"
      />
      <FieldError :id="`gathering-${field.name}-error`" :text="fieldText(errors[field.name])" />
    </div>
    <div class="grid md:grid-cols-2 gap-4 mb-4">
      <div v-for="field in sumFields" :key="field.name" class="flex flex-col">
        <label :for="`gathering-${field.name}`" class="mb-2">{{ t(field.label) }}{{ field.name === 'goal' ? '*' : '' }}</label>
        <input
          :id="`gathering-${field.name}`"
          v-model.number="values[field.name]"
          type="number"
          inputmode="numeric"
          step="1"
          :min="field.name === 'goal' ? 1 : 0"
          :max="LIMITS.goalMax"
          :class="[inputClass, { 'border-radar': errors[field.name] }]"
          :aria-invalid="!!errors[field.name]"
          :aria-describedby="`gathering-${field.name}-error`"
          :data-test="`gathering-${field.name}`"
        />
        <p v-if="field.name === 'collected'" class="text-sm text-sage mt-1">{{ t('gathering.collected_hint') }}</p>
        <FieldError :id="`gathering-${field.name}-error`" :text="fieldText(errors[field.name])" />
      </div>
    </div>
    <div v-if="!initial" class="w-full flex flex-col mb-4">
      <label for="gathering-durationDays" class="mb-2">{{ t('gathering.duration') }}*</label>
      <input
        id="gathering-durationDays"
        v-model.number="values.durationDays"
        type="number"
        inputmode="numeric"
        step="1"
        min="1"
        :max="LIMITS.gatheringDaysMax"
        :class="[inputClass, 'md:max-w-[calc(50%-0.5rem)]', { 'border-radar': errors.durationDays }]"
        :aria-invalid="!!errors.durationDays"
        aria-describedby="gathering-durationDays-hint gathering-durationDays-error"
        data-test="gathering-durationDays"
      />
      <p id="gathering-durationDays-hint" class="text-sm text-sage mt-1">{{ t('gathering.duration_hint') }}</p>
      <FieldError id="gathering-durationDays-error" :text="fieldText(errors.durationDays)" />
    </div>
    <div class="w-full flex flex-col mb-4">
      <label for="gathering-jar" class="mb-2">{{ t('gathering.jar') }}*</label>
      <input
        id="gathering-jar"
        v-model="values.jarUrl"
        type="text"
        inputmode="url"
        placeholder="send.monobank.ua/jar/..."
        :class="[inputClass, { 'border-radar': errors.jarUrl }]"
        :aria-invalid="!!errors.jarUrl"
        aria-describedby="gathering-jar-error"
        data-test="gathering-jarUrl"
      />
      <FieldError id="gathering-jar-error" :text="fieldText(errors.jarUrl)" />
    </div>
    <AnnouncementPhotoUploader v-model="newPhotos" :existing="existingPhotos" @remove-existing="removeExisting" />
    <AnnouncementCategoryChips v-model="values.categoryId" :categories="categories" :error="errors.categoryId" />
    <label class="flex items-start gap-3 cursor-pointer p-3 mb-6 border-2 rounded-lg border-sage bg-almost-white">
      <input v-model="values.isUrgent" type="checkbox" class="mt-1 h-5 w-5 accent-forest" data-test="gathering-isUrgent" />
      <span
        ><span class="font-bold">{{ t('gathering.urgent') }}</span
        ><br /><span class="text-sm text-sage">{{ t('gathering.urgent_hint') }}</span></span
      >
    </label>
    <div role="alert">
      <p v-if="generalError" class="mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2" data-test="form-error">{{ generalError }}</p>
    </div>
    <AppButton size="lg" type="submit" :loading="submitting" class="w-full mb-6" data-test="gathering-submit">{{
      t(initial ? 'save_changes' : 'publish')
    }}</AppButton>
  </form>
</template>

<script setup lang="ts">
// Imports
import type { Category, Photo } from '~/types/announcement';
import type { Gathering, GatheringPayload } from '~/types/gathering';
import { LIMITS, normalizeJarUrl, validateGathering, type GatheringField, type GatheringFormValues } from '~/utils/validation';

// Props
const props = withDefaults(defineProps<{ categories: Category[]; initial?: Gathering | null }>(), { initial: null });

// Composables
const { sessionEnded } = useAuth();
const { show } = useFlash();
const gatherings = useGatherings();

// Utils
const { t } = useI18n();
const route = useRoute();
const errorText = useApiErrorText();
const fieldText = useFieldErrorText();

// Data
const values = reactive<GatheringFormValues>({
  title: props.initial?.title ?? '',
  description: props.initial?.description ?? '',
  whoNeedsHelp: props.initial?.whoNeedsHelp ?? '',
  whereSpent: props.initial?.whereSpent ?? '',
  categoryId: props.initial?.category.id ?? null,
  goal: props.initial?.goal ?? '',
  collected: props.initial?.collected ?? 0,
  jarUrl: props.initial?.jarUrl ?? '',
  isUrgent: props.initial?.isUrgent ?? false,
  ...(props.initial ? {} : { durationDays: LIMITS.gatheringDaysMax }),
});
const newPhotos = ref<File[]>([]);
const existingPhotos = ref<Photo[]>([...(props.initial?.photos ?? [])]);
const removedPhotoIds = ref<number[]>([]);
const errors = ref<Partial<Record<GatheringField, string>>>({});
const generalError = ref('');
const submitting = ref(false);

// Constants
const inputClass = 'w-full p-3 border-2 rounded-lg outline-none bg-almost-white border-sage focus:border-forest';
const textFields = [
  { name: 'title', label: 'gathering.name', max: LIMITS.titleMax, rows: undefined },
  { name: 'description', label: 'description', max: LIMITS.descriptionMax, rows: 6 },
  { name: 'whoNeedsHelp', label: 'gathering.who', max: LIMITS.gatheringTextMax, rows: 2 },
  { name: 'whereSpent', label: 'gathering.where', max: LIMITS.gatheringTextMax, rows: 2 },
] as const;
const sumFields = [
  { name: 'goal', label: 'gathering.goal' },
  { name: 'collected', label: 'gathering.collected' },
] as const;

// Methods
function removeExisting(photoId: number) {
  removedPhotoIds.value.push(photoId);
  existingPhotos.value = existingPhotos.value.filter((photo) => photo.id !== photoId);
}

async function focusProblem() {
  generalError.value = t('errors.VALIDATION_FAILED');
  await nextTick();
  const target = document.querySelector<HTMLElement>('[aria-invalid="true"]');
  target?.scrollIntoView({ block: 'center', behavior: 'smooth' });
  target?.focus({ preventScroll: true });
}

function payload(): GatheringPayload {
  return {
    title: values.title.trim(),
    description: values.description.trim(),
    whoNeedsHelp: values.whoNeedsHelp.trim(),
    whereSpent: values.whereSpent.trim(),
    categoryId: values.categoryId as number,
    goal: values.goal as number,
    collected: values.collected || 0,
    jarUrl: normalizeJarUrl(values.jarUrl),
    isUrgent: values.isUrgent,
    ...(props.initial ? {} : { durationDays: values.durationDays as number }),
  };
}

async function submit() {
  generalError.value = '';
  errors.value = validateGathering(values);
  if (Object.keys(errors.value).length > 0) return focusProblem();
  submitting.value = true;
  try {
    const saved = props.initial ? await gatherings.update(props.initial.id, payload()) : await gatherings.create(payload());
    let photoProblem = false;
    for (const photoId of removedPhotoIds.value) await gatherings.removePhoto(saved.id, photoId).catch(() => (photoProblem = true));
    for (const file of newPhotos.value) await gatherings.addPhoto(saved.id, file, 'photo').catch(() => (photoProblem = true));
    const done = t(props.initial ? 'changes_saved' : 'gathering.published');
    show(photoProblem ? `${done} ${t('errors.PHOTO_INVALID')}` : done, photoProblem ? 'alert' : 'success');
    await navigateTo(`/gatherings/${saved.id}`);
  } catch (error) {
    const apiError = toApiError(error);
    if (apiError.status === 401) {
      sessionEnded();
      await navigateTo({ path: '/login', query: { redirect: route.fullPath } });
    } else if (apiError.code === 'VALIDATION_FAILED') {
      errors.value = Object.fromEntries(Object.entries(apiError.fields).map(([field, info]) => [field, info.code]));
      await focusProblem();
    } else generalError.value = errorText(apiError, 'errors.SAVE_FAILED');
  } finally {
    submitting.value = false;
  }
}
</script>
