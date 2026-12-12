<template>
  <section class="mt-4 bg-almost-white rounded-3xl p-5" data-test="route-panel">
    <h2 class="font-kharkiv text-xl mb-2">{{ t('route.title') }}</h2>
    <p v-if="approximate" class="text-sm text-sage mb-4" data-test="route-approximate">{{ t('route.approximate_destination') }}</p>
    <p v-if="searchCenter && !hasChosenStart" class="text-sm text-sage mb-4" data-test="route-search-center">{{ t('route.start_search_center') }}</p>
    <div class="flex flex-col md:flex-row md:flex-wrap md:items-center gap-3">
      <AppSelect v-model="mode" :options="modeOptions" :prefix="t('route.mode')" class="shrink-0" data-test="route-mode" @change="changeMode" />
      <AppButton v-if="mode === 'transit'" :href="transitUrl" target="_blank" rel="noopener noreferrer" data-test="route-transit">{{
        t('route.open_transit')
      }}</AppButton>
      <template v-else>
        <AppButton :loading="building" data-test="route-build" @click="build">{{ t(route ? 'route.rebuild' : 'route.build') }}</AppButton>
        <AppButton v-if="route" variant="secondary" data-test="route-clear" @click="clear">{{ t('route.clear') }}</AppButton>
      </template>
    </div>
    <p v-if="problem" class="mt-4 border-l-4 border-radar pl-3" role="alert" data-test="route-problem">{{ t(problem) }}</p>
    <template v-if="route">
      <dl class="grid grid-cols-2 gap-3 mt-4" aria-live="polite">
        <div class="rounded-2xl bg-radar/10 p-4">
          <dd class="font-montserratRegular font-bold text-2xl" data-test="route-distance">{{ formatDistance(route.distanceMeters / 1000, locale) }}</dd>
          <dt class="text-sm text-sage">{{ t('route.distance') }}</dt>
        </div>
        <div class="rounded-2xl bg-sand/50 p-4">
          <dd class="font-montserratRegular font-bold text-2xl" data-test="route-time">{{ duration }}</dd>
          <dt class="text-sm text-sage">{{ t('route.time') }}</dt>
        </div>
      </dl>
      <details v-if="route.steps.length" class="mt-4">
        <summary class="font-montserratMedium text-forest cursor-pointer">{{ t('route.steps') }}</summary>
        <ol class="mt-3 max-h-72 overflow-y-auto" data-test="route-steps">
          <li v-for="(step, index) in route.steps" :key="index" class="flex justify-between gap-4 py-2 border-b border-sand last:border-0">
            <span>{{ step.text }}</span>
            <span v-if="step.meters > 0" class="text-sage text-sm whitespace-nowrap">{{ formatDistance(step.meters / 1000, locale) }}</span>
          </li>
        </ol>
      </details>
    </template>
    <p class="text-sm text-sage mt-3">{{ t(mode === 'transit' ? 'route.transit_hint' : 'route.pick_start') }}</p>
  </section>
</template>

<script setup lang="ts">
import type { Map as LeafletMap, CircleMarker } from 'leaflet';
import type { GeoPoint } from '~/types/announcement';
import { deviceMapPosition } from '~/utils/map';
import { buildRoute, transitDirectionsUrl, travelTime, type BuiltRoute, type RoutePoint, type TravelMode } from '~/utils/routing';

const props = defineProps<{ map: LeafletMap | null; target: GeoPoint; approximate: boolean; searchCenter?: RoutePoint | null }>();
const { user } = useAuth();
const { t, locale } = useI18n();
const config = useRuntimeConfig();

const position = ref<RoutePoint | null>(null);
const hasChosenStart = ref(false);
const mode = ref<TravelMode | 'transit'>('car');
const route = shallowRef<BuiltRoute | null>(null);
const building = ref(false);
const problem = ref('');
const modes: (TravelMode | 'transit')[] = ['car', 'foot', 'transit', 'bike'];
let L: typeof import('leaflet') | null = null;
let startMarker: CircleMarker | null = null;
let controller: AbortController | undefined;

const destination = computed<RoutePoint>(() => ({ lat: props.target.latitude, lng: props.target.longitude }));
const modeOptions = computed(() => modes.map((value) => ({ value, label: t(`route.${value}`) })));
const transitUrl = computed(() => transitDirectionsUrl(destination.value, hasChosenStart.value ? position.value : (props.searchCenter ?? null)));
const duration = computed(() => {
  if (!route.value) return '';
  const time = travelTime(route.value.seconds);
  return t(time.h ? 'route.hours' : 'route.minutes', time);
});

async function findPosition() {
  try {
    const permission = await navigator.permissions.query({ name: 'geolocation' });
    if (permission.state === 'granted') {
      const found = await deviceMapPosition(navigator.geolocation);
      if (!hasChosenStart.value) position.value = found;
    }
  } catch {
    // The profile city remains the fallback.
  }
  if (!hasChosenStart.value) position.value ??= cityCoordinates(user.value?.city);
}

function drawStart(point: RoutePoint) {
  if (!L || !props.map) return;
  startMarker?.remove();
  startMarker = L.circleMarker([point.lat, point.lng], { radius: 8, color: '#ffffff', weight: 3, fillColor: '#4A5D23', fillOpacity: 1 })
    .bindTooltip(t('route.from_here'))
    .addTo(props.map);
}

async function buildFrom(start: RoutePoint) {
  position.value = start;
  if (mode.value === 'transit') {
    drawStart(start);
    return;
  }
  controller?.abort();
  const current = new AbortController();
  controller = current;
  building.value = true;
  problem.value = '';
  drawStart(start);
  try {
    const built = await buildRoute({
      map: () => props.map,
      from: start,
      to: destination.value,
      mode: mode.value,
      locale: locale.value,
      urlTemplate: config.public.osrmUrl,
      signal: current.signal,
    });
    route.value?.remove();
    route.value = built;
  } catch {
    if (!current.signal.aborted) problem.value = 'route.unavailable';
  } finally {
    if (controller === current) building.value = false;
  }
}

async function build() {
  if (hasChosenStart.value && position.value) return buildFrom(position.value);
  if (props.searchCenter) return buildFrom(props.searchCenter);
  building.value = true;
  problem.value = '';
  try {
    await buildFrom(await deviceMapPosition(navigator.geolocation));
  } catch (error) {
    building.value = false;
    problem.value = (error as { code?: number }).code === 1 ? 'route.location_denied' : 'route.location_unknown';
  }
}

function clear() {
  controller?.abort();
  route.value?.remove();
  route.value = null;
  startMarker?.remove();
  startMarker = null;
  building.value = false;
}

function changeMode() {
  if (mode.value === 'transit') {
    clear();
    return;
  }
  const start = hasChosenStart.value ? position.value : (props.searchCenter ?? position.value);
  if ((route.value || building.value) && start) void buildFrom(start);
}

function mapClick(event: import('leaflet').LeafletMouseEvent) {
  hasChosenStart.value = true;
  void buildFrom({ lat: event.latlng.lat, lng: event.latlng.lng });
}

watch(locale, () => {
  const start = hasChosenStart.value ? position.value : (props.searchCenter ?? position.value);
  if (route.value && start) void buildFrom(start);
});
watch(destination, () => clear());
watch(
  () => props.searchCenter,
  () => {
    if (!hasChosenStart.value) clear();
  }
);

onMounted(async () => {
  const imported = await import('leaflet');
  L = ((imported as any).default ?? imported) as typeof import('leaflet');
  props.map?.on('click', mapClick);
  if (!props.searchCenter) void findPosition();
});
onBeforeUnmount(() => {
  clear();
  props.map?.off('click', mapClick);
});
</script>
