<template>
  <div class="w-full mt-[2vh] px-4">
    <!-- the title stays on one line; when the controls do not fit next to it, they move under it -->
    <div class="flex flex-col md:flex-row md:flex-wrap md:items-center md:justify-between gap-4">
      <h1 class="font-kharkiv text-h5 sm:text-h3 xl:text-h2 md:whitespace-nowrap break-words">{{ t('advertisement') }}</h1>

      <div class="flex flex-col md:flex-row md:space-x-4 gap-4 md:gap-0 items-stretch md:items-center">
        <AppButton v-if="canPublish" to="/add-announcement" data-test="add-announcement" class="w-full md:w-auto"
          ><AppIcon name="plus" />{{ role === 'volunteer' ? t('offer_help') : t('create_request') }}</AppButton
        >
        <AppSelect
          v-if="view === 'list' && !filters.q"
          :model-value="sort"
          :options="selectSortOptions"
          :prefix="t('sort_by')"
          data-test="sort-button"
          @update:model-value="chooseSort"
        />
      </div>
    </div>

    <div class="flex flex-col md:flex-row md:items-center gap-4 mt-6">
      <div class="inline-flex rounded-full border-2 border-forest overflow-hidden self-start" role="group" :aria-label="t('view_switch')">
        <button
          v-for="option in viewOptions"
          :key="option"
          type="button"
          class="px-6 py-2 font-montserratMedium transition"
          :class="view === option ? 'bg-forest text-almost-white' : 'text-forest hover:bg-sand'"
          :aria-pressed="view === option"
          :data-test="`view-${option}`"
          @click="switchView(option)"
        >
          {{ t(`view_${option}`) }}
        </button>
      </div>
      <AppSelect v-model="radius" :options="radiusOptions" :prefix="t(view === 'map' ? 'map_scale' : 'radius')" data-test="radius" @change="chooseRadius" />
      <p v-if="radiusCounter && !filters.q" class="font-montserratMedium text-forest" data-test="radius-counter">{{ radiusCounter }}</p>
    </div>

    <FeedFilters
      v-model="selection"
      :active="(!!radius && (view === 'list' || mapScale !== defaultRadius)) || location.latitude !== null"
      :total="view === 'map' ? (filters.q ? mapData?.total : null) : loading || loadError ? null : total"
      @reset="resetLocation"
    >
      <AnnouncementLocationPicker v-model="location" search />
      <template #chips>
        <button
          v-if="radius && (view === 'list' || mapScale !== defaultRadius)"
          type="button"
          class="inline-flex gap-1.5 items-center rounded-full bg-forest text-almost-white px-3 py-1 hover:bg-olive transition"
          @click="clearRadius"
        >
          {{ t('radius_km', { km: radius }) }} <AppIcon name="close" class="h-3.5 w-3.5" />
        </button>
        <button
          v-if="location.latitude !== null"
          type="button"
          class="inline-flex gap-1.5 items-center rounded-full bg-forest text-almost-white px-3 py-1 hover:bg-olive transition"
          @click="resetLocation"
        >
          {{ location.address || t('search.center') }} <AppIcon name="close" class="h-3.5 w-3.5" />
        </button>
      </template>
    </FeedFilters>
    <p v-if="locationNote" class="mt-4 border-l-4 border-sage bg-almost-white rounded-r-lg px-3 py-2" role="status">{{ locationNote }}</p>
    <p v-if="!isAuthenticated" class="mt-4 border-l-4 border-sage bg-almost-white rounded-r-lg px-3 py-2" data-test="guest-note">
      {{ t('guest_note') }}
      <NuxtLink to="/login" class="font-bold underline hover:text-forest">{{ t('log_in') }}</NuxtLink> /
      <NuxtLink to="/registration" class="font-bold underline hover:text-forest">{{ t('to_register') }}</NuxtLink>
    </p>

    <div v-if="view === 'map'" class="mt-6">
      <AnnouncementMap
        :query="filters.q"
        :center="mapCenter"
        :radius-km="mapScale"
        :markers="mapData?.items ?? []"
        @center-change="changeCenter"
        @unavailable="mapUnavailable"
      />
      <p v-if="mapData && mapData.total === 0" class="mt-4 text-center font-montserratMedium" data-test="map-empty">
        {{ filtered ? emptyMessage : t('map_empty') }}
      </p>
      <p v-if="mapError" class="mt-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2" role="alert">
        {{ errorText(mapError, filtered ? errorKey : 'errors.LIST_UNAVAILABLE') }}
      </p>
    </div>

    <LoadingSpinner v-else-if="!loadedOnce" />

    <template v-else>
      <!-- the same card grid as the gatherings and the "mine" lists -->
      <div v-if="items.length > 0" class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-3 gap-6 mt-8" data-test="list">
        <AnnouncementCard v-for="item in items" :key="item.id" :announcement="item" :query="filters.q" />
      </div>

      <div v-else-if="!loadError" class="flex flex-col items-center justify-center my-[10%] w-full text-charcoal" data-test="empty">
        <img src="~/assets/images/NothingFound.png" alt="" class="xl:w-[20vw] xl:h-auto sm:w-[50vw] md:w-[20vw] md:h-auto mb-4" />
        <div class="text-center font-montserratMedium">
          {{ filtered ? emptyMessage : listRadius && position ? t('radius_empty', { km: listRadius }) : t('no_announcements_nearby') }}
          {{ filters.q ? t('search.radius') : '' }}
        </div>
      </div>

      <div v-if="loadError" class="my-10 text-center" role="alert">
        <p class="mb-4 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2 inline-block" data-test="list-error">
          {{ errorText(loadError, filtered ? errorKey : 'errors.LIST_UNAVAILABLE') }}
        </p>
        <div>
          <AppButton variant="secondary" @click="load(items.length === 0)">{{ t('try_again') }}</AppButton>
        </div>
      </div>
      <div v-if="hasMore && items.length > 0 && !loadError" class="w-full flex justify-center mt-8">
        <AppButton :loading="loading" data-test="show-more" @click="load(false)">{{ t('show_more') }}</AppButton>
      </div>
      <div ref="sentinel" class="h-1" aria-hidden="true" />
    </template>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { ApiError } from '~/composables/useApi';
import {
  SEARCH_RADII_KM,
  type AnnouncementListItem,
  type AnnouncementSort,
  type LocationValue,
  type MapAnnouncements,
  type SearchRadiusKm,
} from '~/types/announcement';
import { loadMapPages, deviceMapPosition, resolveMapPosition } from '~/utils/map';

// Composables
const { user, isAuthenticated, role, canPublish } = useAuth();
const announcements = useAnnouncements();
const searchCenter = useSearchCenter();

// Utils
const { t } = useI18n();
const errorText = useApiErrorText();
useHead({ title: computed(() => t('helmet_main')), meta: [{ name: 'description', content: computed(() => t('main_description')) }] });

// Data
const items = ref<AnnouncementListItem[]>([]);
const page = ref(1);
const hasMore = ref(true);
const loading = ref(false);
const loadedOnce = ref(false);
const loadError = ref<ApiError | null>(null);
const sort = ref<AnnouncementSort>('newest');
const position = ref<{ lat: number; lng: number } | null>(null);
const locationNote = ref('');
const sentinel = ref<HTMLElement | null>(null);
const view = ref<'list' | 'map'>('list');
const locationKey = `feed.${user.value?.id ?? 'guest'}.location`;
const defaultRadius = computed<SearchRadiusKm>(() =>
  user.value?.defaultSearchRadiusKm && SEARCH_RADII_KM.includes(user.value.defaultSearchRadiusKm) ? user.value.defaultSearchRadiusKm : 10
);
const hasProfileCenter = Boolean(cityCoordinates(user.value?.city));
const radiusCustomized = ref(false);
const listRadius = ref<SearchRadiusKm | null>(isAuthenticated.value && hasProfileCenter ? defaultRadius.value : null);
const mapScale = ref<SearchRadiusKm>(defaultRadius.value);
const location = ref<LocationValue>({ address: '', latitude: null, longitude: null });
try {
  const saved = JSON.parse(sessionStorage.getItem(locationKey) ?? 'null');
  if (saved?.customized === true) {
    radiusCustomized.value = true;
    if (saved.radius === null) listRadius.value = null;
    else if (SEARCH_RADII_KM.includes(saved.radius)) listRadius.value = saved.radius;
  } else if (saved && SEARCH_RADII_KM.includes(saved.radius)) {
    listRadius.value = saved.radius;
  }
  if (saved && SEARCH_RADII_KM.includes(saved.mapScale)) mapScale.value = saved.mapScale;
  else if (listRadius.value) mapScale.value = listRadius.value;
  if (saved && Number.isFinite(saved.lat) && Number.isFinite(saved.lng)) {
    location.value = { address: '', latitude: saved.lat, longitude: saved.lng };
  }
} catch {
  /* Use defaults when session storage is unavailable. */
}
const total = ref(0);
const mapPosition = ref<{ lat: number; lng: number } | null>(null);
const mapData = ref<MapAnnouncements | null>(null);
const mapError = ref<ApiError | null>(null);

// Constants
let observer: IntersectionObserver | null = null;
let request = 0;
let mapTimer: ReturnType<typeof setInterval> | undefined;
let mapController: AbortController | undefined;
let located: Promise<{ lat: number; lng: number }> | null = null;
const viewOptions = ['list', 'map'] as const;
const KYIV = { lat: 50.4501, lng: 30.5234 };
const MAP_REFRESH_MS = 5000;
const sortOptions: { value: AnnouncementSort; label: string }[] = [
  { value: 'newest', label: 'sort_newest' },
  { value: 'urgent', label: 'sort_urgent' },
  { value: 'nearest', label: 'sort_nearest' },
];

// Computed
const { selection, filters, filtered, emptyMessage, errorKey } = useFeedFilters(
  'announcements',
  role.value === 'person_in_need' ? 'helpOffer' : role.value === 'volunteer' ? 'helpRequest' : undefined
);
const visibleSortOptions = computed(() => (filters.value.type === 'helpOffer' ? sortOptions.filter((option) => option.value !== 'urgent') : sortOptions));
const selectSortOptions = computed(() => visibleSortOptions.value.map((option) => ({ value: option.value, label: t(option.label) })));
const radiusOptions = computed<{ value: SearchRadiusKm | null; label: string }[]>(() => [
  ...(view.value === 'list' ? [{ value: null, label: t('radius_any') }] : []),
  ...SEARCH_RADII_KM.map((km) => ({ value: km, label: t('radius_km', { km }) })),
]);
/** The list and the map keep their own radius, so looking at the map does not narrow the list. */
const radius = computed<SearchRadiusKm | null>({
  get: () => (view.value === 'map' ? mapScale.value : listRadius.value),
  set: (next) => {
    if (view.value === 'list') listRadius.value = next;
    else if (next) mapScale.value = next;
  },
});
const mapCenter = computed(() => mapPosition.value ?? position.value ?? KYIV);
const radiusCounter = computed(() => (view.value === 'map' && mapData.value ? t('map_area_count', { count: mapData.value.total, km: mapScale.value }) : ''));

// Methods
function useProfileCity(): boolean {
  const coordinates = cityCoordinates(user.value?.city);
  if (coordinates) {
    position.value = coordinates;
    if (!mapPosition.value) searchCenter.value = coordinates;
  }
  return coordinates !== null;
}

function askPosition(options: PositionOptions): Promise<'ok' | 'denied' | 'unavailable'> {
  return new Promise((resolve) => {
    navigator.geolocation.getCurrentPosition(
      (result) => {
        position.value = { lat: result.coords.latitude, lng: result.coords.longitude };
        if (!mapPosition.value) searchCenter.value = position.value;
        resolve('ok');
      },
      (error) => resolve(error.code === error.PERMISSION_DENIED ? 'denied' : 'unavailable'),
      options
    );
  });
}

async function requestDevicePosition(): Promise<'ok' | 'denied' | 'unavailable'> {
  if (!('geolocation' in navigator)) return 'unavailable';
  const first = await askPosition({ timeout: 8000, maximumAge: 300_000 });
  return first === 'unavailable' ? askPosition({ enableHighAccuracy: false, timeout: 15000, maximumAge: Infinity }) : first;
}

async function load(reset: boolean) {
  if (!reset && loading.value) return;
  const current = ++request;
  loading.value = true;
  loadError.value = null;
  if (reset) {
    items.value = [];
    loadedOnce.value = false;
    page.value = 1;
    hasMore.value = true;
  }
  try {
    const result = await announcements.list({
      page: page.value,
      sort: sort.value,
      ...filters.value,
      lat: position.value?.lat,
      lng: position.value?.lng,
      radius: position.value && listRadius.value ? listRadius.value : undefined,
    });
    if (current !== request) return;
    total.value = result.total;
    items.value = reset ? result.items : [...items.value, ...result.items];
    hasMore.value = result.hasMore;
    page.value += 1;
  } catch (error) {
    if (current === request) loadError.value = toApiError(error);
  } finally {
    if (current === request) {
      loading.value = false;
      loadedOnce.value = true;
    }
  }
}

async function chooseSort(next: AnnouncementSort) {
  locationNote.value = '';
  if (next === 'nearest' && !position.value) {
    const granted = (await requestDevicePosition()) === 'ok' || useProfileCity();
    if (!granted) {
      locationNote.value = t('nearest_needs_location');
      return;
    }
  }
  sort.value = next;
  await load(true);
}

/** Device location (the profile city or Kyiv as a fallback), asked once per visit. */
function locate(): Promise<{ lat: number; lng: number }> {
  located ??= (async () => {
    const city = cityCoordinates(user.value?.city);
    const result = await resolveMapPosition(() => deviceMapPosition(navigator.geolocation), city ?? KYIV);
    if (!mapPosition.value && (result.source === 'device' || city)) searchCenter.value = result.position;
    if (result.source !== 'device') {
      locationNote.value = result.denied ? t('map_location_denied') : t('map_location_unknown', { place: city ? user.value?.city : t('kyiv') });
    }
    return result.position;
  })();
  return located;
}

async function loadMap() {
  if (view.value !== 'map') return;
  mapController?.abort();
  const controller = new AbortController();
  mapController = controller;
  try {
    // without viewport bounds the API returns only announcements inside the radius circle
    const result = await loadMapPages(
      announcements.map,
      { lat: mapCenter.value.lat, lng: mapCenter.value.lng, radius: mapScale.value, ...filters.value },
      controller.signal
    );
    if (controller.signal.aborted) return;
    mapData.value = result;
    mapError.value = null;
  } catch (error) {
    if (controller.signal.aborted) return;
    mapError.value = toApiError(error);
  } finally {
    if (mapController === controller) mapController = undefined;
  }
}

function stopMapRefresh() {
  clearInterval(mapTimer);
  mapController?.abort();
  mapTimer = undefined;
}

async function switchView(next: 'list' | 'map') {
  if (view.value === next) return;
  view.value = next;
  locationNote.value = '';
  stopMapRefresh();
  if (next === 'map') {
    mapData.value = null;
    // The map shows announcements inside the radius circle; a radius chosen in the list is the starting one.
    if (listRadius.value) mapScale.value = listRadius.value;
    const point = mapPosition.value ?? (await locate());
    // a click on the map while the location was being resolved wins
    mapPosition.value ??= point;
    await loadMap();
    if (view.value === 'map')
      mapTimer = setInterval(() => {
        if (!mapController) void loadMap();
      }, MAP_REFRESH_MS);
  } else {
    await load(true);
  }
}

async function chooseRadius(next: SearchRadiusKm | null) {
  locationNote.value = '';
  radiusCustomized.value = true;
  if (view.value === 'map') {
    listRadius.value = next;
    position.value = mapCenter.value;
    await loadMap();
    return;
  }
  if (next) {
    position.value = mapPosition.value ?? (await locate());
    sort.value = 'nearest';
  }
  await load(true);
}

function refresh() {
  if (view.value === 'list') void load(true);
  else {
    mapData.value = null;
    void loadMap();
  }
}

function changeCenter(point: { lat: number; lng: number }) {
  location.value = { address: '', latitude: point.lat, longitude: point.lng };
}
function clearRadius() {
  radiusCustomized.value = true;
  listRadius.value = null;
  mapScale.value = defaultRadius.value;
  refresh();
}
function resetLocation() {
  location.value = { address: '', latitude: null, longitude: null };
  mapPosition.value = null;
  position.value = null;
  searchCenter.value = null;
  locationNote.value = '';
  if (isAuthenticated.value) useProfileCity();
  sort.value = 'newest';
  clearRadius();
}

async function mapUnavailable() {
  await switchView('list');
  locationNote.value = t('map_unavailable');
}

// Watchers
watch(
  [listRadius, mapScale, radiusCustomized, location],
  () => {
    try {
      sessionStorage.setItem(
        locationKey,
        JSON.stringify({
          radius: listRadius.value,
          mapScale: mapScale.value,
          customized: radiusCustomized.value,
          lat: location.value.latitude,
          lng: location.value.longitude,
        })
      );
    } catch {
      /* Keep in-memory filters. */
    }
  },
  { deep: true }
);
watch(filters, () => {
  if (filters.value.type === 'helpOffer' && sort.value === 'urgent') sort.value = 'newest';
  refresh();
});
function applyCenter(setRadius = true) {
  const { latitude, longitude } = location.value;
  if (latitude === null || longitude === null) return;
  const point = { lat: latitude, lng: longitude };
  mapPosition.value = point;
  searchCenter.value = point;
  position.value = point;
  locationNote.value = '';
  if (setRadius) listRadius.value ??= mapScale.value;
}
watch(
  () => [location.value.latitude, location.value.longitude],
  ([lat, lng], previous) => {
    if (previous[0] === lat && previous[1] === lng) return;
    if (lat === null || lng === null) {
      if (mapPosition.value) {
        mapPosition.value = null;
        searchCenter.value = null;
        position.value = null;
        if (isAuthenticated.value) useProfileCity();
        clearRadius();
      }
      return;
    }
    applyCenter();
    refresh();
  }
);

// Lifecycle
onMounted(async () => {
  if (isAuthenticated.value) useProfileCity();
  if (location.value.latitude !== null) applyCenter(false);
  else if (listRadius.value && !position.value) position.value = await locate();
  await load(true);
});
onMounted(() => {
  observer = new IntersectionObserver(
    (entries) => {
      if (entries.some((entry) => entry.isIntersecting) && hasMore.value && !loading.value && loadedOnce.value && !loadError.value) {
        void load(false);
      }
    },
    { rootMargin: '200px' }
  );
  watch(
    sentinel,
    (element, previous) => {
      if (previous) observer?.unobserve(previous);
      if (element) observer?.observe(element);
    },
    { immediate: true }
  );
});
onBeforeUnmount(() => {
  request++;
  observer?.disconnect();
  stopMapRefresh();
});
</script>
