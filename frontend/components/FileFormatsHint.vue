<template>
  <ul class="text-sm text-sage" data-test="file-formats">
    <li v-for="kind in kinds" :key="kind">
      <template v-if="kinds.length > 1">{{ t(`upload.${kind}`) }}: </template
      >{{ t('upload.formats', { formats: formatNames(kind), size: maxMegabytes(kind) }) }}
    </li>
  </ul>
</template>

<script setup lang="ts">
// Imports
import { formatNames, maxMegabytes, type UploadKind } from '~/utils/files';

// Props
defineProps<{ kinds: UploadKind[] }>();

// Utils
const { t } = useI18n();
</script>
