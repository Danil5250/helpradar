<template>
  <section id="report" class="scroll-mt-32 bg-almost-white rounded-3xl p-6 md:p-8 mt-8" data-test="gathering-report-section">
    <h2 class="font-kharkiv text-h5 mb-4">{{ t('gathering.report') }}</h2>
    <form v-if="editing" novalidate @submit.prevent="save">
      <label for="gathering-report-text" class="block mb-2">{{ t('gathering.report_text') }}*</label>
      <textarea
        id="gathering-report-text"
        v-model="text"
        rows="5"
        class="w-full p-3 border-2 rounded-lg outline-none bg-almost-white border-sage focus:border-forest resize-none"
        :class="{ 'border-radar': error }"
        :maxlength="LIMITS.descriptionMax"
        :aria-invalid="!!error"
        aria-describedby="gathering-report-error"
        data-test="gathering-report-text"
      />
      <FieldError id="gathering-report-error" :text="error" class="mb-3" />
      <AnnouncementPhotoUploader v-model="newPhotos" :existing="existing" class="mt-3" @remove-existing="removeExisting" />
      <div class="flex flex-wrap gap-3">
        <AppButton type="submit" :loading="saving" data-test="gathering-report-save">{{ t('gathering.save_report') }}</AppButton>
        <AppButton v-if="gathering.report" variant="secondary" @click="editing = false">{{ t('close') }}</AppButton>
      </div>
    </form>
    <template v-else>
      <p v-if="gathering.report" class="whitespace-pre-line break-words" data-test="gathering-report-view">{{ gathering.report }}</p>
      <p v-else class="text-sage">{{ t('gathering.report_empty') }}</p>
      <GatheringPhotos v-if="gathering.reportPhotos.length" :photos="gathering.reportPhotos" class="mt-4" />
      <AppButton v-if="gathering.isOwner" variant="secondary" class="mt-5" data-test="gathering-report-edit" @click="edit">{{
        t('gathering.edit_report')
      }}</AppButton>
    </template>
  </section>
</template>

<script setup lang="ts">
// Imports
import type { Photo } from '~/types/announcement';
import type { Gathering } from '~/types/gathering';
import { LIMITS } from '~/utils/validation';

// Props
const props = defineProps<{ gathering: Gathering }>();

// Emits
const emit = defineEmits<{ updated: [gathering: Gathering] }>();

// Composables
const { show } = useFlash();
const gatherings = useGatherings();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();

// Data
const editing = ref(false);
const text = ref('');
const newPhotos = ref<File[]>([]);
const existing = ref<Photo[]>([]);
const removed = ref<number[]>([]);
const error = ref('');
const saving = ref(false);

// Methods
function edit() {
  text.value = props.gathering.report ?? '';
  newPhotos.value = [];
  existing.value = [...props.gathering.reportPhotos];
  removed.value = [];
  error.value = '';
  editing.value = true;
}

function removeExisting(id: number) {
  removed.value.push(id);
  existing.value = existing.value.filter((photo) => photo.id !== id);
}

async function save() {
  const length = text.value.trim().length;
  error.value = length < LIMITS.descriptionMin || length > LIMITS.descriptionMax ? t('errors.REPORT_INVALID') : '';
  if (error.value || saving.value) return;
  saving.value = true;
  try {
    const { id } = props.gathering;
    await gatherings.saveReport(id, text.value.trim());
    let photoProblem = false;
    for (const photoId of removed.value) await gatherings.removePhoto(id, photoId).catch(() => (photoProblem = true));
    for (const file of newPhotos.value) await gatherings.addPhoto(id, file, 'report').catch(() => (photoProblem = true));
    emit('updated', await gatherings.get(id));
    editing.value = false;
    show(photoProblem ? `${t('gathering.report_saved')} ${t('errors.PHOTO_INVALID')}` : t('gathering.report_saved'), photoProblem ? 'alert' : 'success');
  } catch (failure) {
    error.value = errorText(toApiError(failure), 'errors.SAVE_FAILED');
  } finally {
    saving.value = false;
  }
}

// Lifecycle
onMounted(() => {
  if (props.gathering.isOwner && !props.gathering.report) edit();
});
</script>
