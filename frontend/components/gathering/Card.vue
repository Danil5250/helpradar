<template>
  <article class="bg-almost-white rounded-3xl flex flex-col h-full overflow-hidden" :data-test="`gathering-${gathering.id}`">
    <div class="flex items-center p-4 mt-4 ml-4">
      <img :src="gathering.author.avatarUrl" alt="" class="w-16 h-16 rounded-full object-cover mr-3" />
      <div>
        <p class="font-montserratMedium xl:text-pl">
          <NuxtLink :to="`/users/${gathering.author.id}`" class="underline hover:text-forest">{{ gathering.author.name }}</NuxtLink>
        </p>
        <p class="text-sm font-montserratMedium flex items-center gap-2">
          <span>{{ timeAgo(gathering.createdAt, locale) }}</span>
          <span v-if="gathering.author.rating" :title="t('rating')">★ {{ gathering.author.rating.toFixed(1) }}</span>
        </p>
      </div>
    </div>
    <GatheringBadges :query="query" :gathering="gathering" />
    <div class="p-4 mx-4 flex-1 flex flex-col">
      <h2 class="font-montserratMedium text-lg mb-2 break-words"><SearchHighlight :text="gathering.title" :query="query" /></h2>
      <p class="text-sm text-sage mb-3 break-words line-clamp-3"><SearchHighlight :text="gathering.description" :query="query" /></p>
      <p class="mb-2 break-words line-clamp-2">{{ gathering.whoNeedsHelp }}</p>
      <p class="mb-5 break-words line-clamp-2">{{ gathering.whereSpent }}</p>
      <p v-if="gathering.status === 'Active'" class="text-sm text-sage mb-3" data-test="gathering-expires">
        {{ t('gathering.expires_on', { date: formatDate(gathering.expiresAt, locale) }) }}
      </p>
      <GatheringProgress :gathering="gathering" class="mt-auto" />
    </div>
    <div class="px-8 pb-8 w-full max-w-xs mx-auto flex flex-col gap-3">
      <AppButton :to="`/gatherings/${gathering.id}`" block :data-test="`gathering-details-${gathering.id}`">{{ t('more_details') }}</AppButton>
      <GatheringActions :gathering="gathering" :manage="manage" @updated="emit('updated', $event)" @deleted="emit('deleted')" />
    </div>
  </article>
</template>

<script setup lang="ts">
// Imports
import type { Gathering } from '~/types/gathering';

// Props
withDefaults(defineProps<{ query?: string; gathering: Gathering; manage?: boolean }>(), { manage: false, query: '' });

// Emits
const emit = defineEmits<{ updated: [gathering: Gathering]; deleted: [] }>();

// Utils
const { t, locale } = useI18n();
</script>
