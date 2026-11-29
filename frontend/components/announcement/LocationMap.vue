<template>
  <div>
    <div
      ref="element"
      class="w-full rounded-2xl border-2 border-sage z-0"
      :class="canBuildRoute ? 'h-80' : 'h-56'"
      :role="canBuildRoute ? 'application' : 'img'"
      :aria-label="t(locationText)"
      data-test="location-map"
    />
    <p class="text-sm mt-1 text-sage">{{ t(exact ? (isOwner ? 'exact_location_hint' : 'route.exact_location_open_hint') : 'approximate_area') }}</p>
    <p v-if="straightDistance" class="mt-2 flex items-center gap-2 font-montserratMedium text-sm" data-test="straight-distance">
      <AppIcon name="crosshair" class="h-4 w-4 text-forest" />{{ straightDistance }}
    </p>

    <section v-if="canBuildRoute && exact" class="mt-4 bg-almost-white rounded-3xl p-5" data-test="route-panel">
      <h2 class="font-kharkiv text-xl mb-4">{{ t('route.title') }}</h2>
      <div class="flex flex-col md:flex-row md:flex-wrap md:items-center gap-3">
        <AppSelect v-model="mode" :options="modeOptions" :prefix="t('route.mode')" class="shrink-0" data-test="route-mode" @change="route && build()" />
        <AppButton is-filled :loading="building" data-test="route-build" @click="build">{{ t(route ? 'route.rebuild' : 'route.build') }}</AppButton>
        <AppButton v-if="route" has-outline data-test="route-clear" @click="clear">{{ t('route.clear') }}</AppButton>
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
      <p class="text-sm text-sage mt-3">{{ t('route.pick_start') }}</p>
    </section>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { GeoPoint } from '~/types/announcement';
import { deviceMapPosition } from '~/utils/map';
import { buildRoute, straightDistanceKm, travelTime, type BuiltRoute, type RoutePoint, type TravelMode } from '~/utils/routing';

// Props
const props = withDefaults(defineProps<{ approx: GeoPoint; exact?: GeoPoint | null; isOwner?: boolean; canBuildRoute?: boolean }>(), {
  exact: null,
  isOwner: false,
  canBuildRoute: false,
});

// Composables
const { user } = useAuth();

// Utils
const { t, locale } = useI18n();
const config = useRuntimeConfig();

// Data
const element = ref<HTMLElement | null>(null);
const position = ref<RoutePoint | null>(null);
const mode = ref<TravelMode>('car');
const route = shallowRef<BuiltRoute | null>(null);
const building = ref(false);
const problem = ref('');

// Constants
const modes: TravelMode[] = ['car', 'bike', 'foot'];
let L: typeof import('leaflet') | null = null;
let map: import('leaflet').Map | null = null;
let startMarker: import('leaflet').CircleMarker | null = null;
let controller: AbortController | undefined;

// Computed
const locationText = computed(() => (props.exact ? (props.isOwner ? 'exact_location' : 'route.exact_location_open') : 'approximate_area'));
const target = computed<RoutePoint>(() => {
  const point = props.exact ?? props.approx;
  return { lat: point.latitude, lng: point.longitude };
});
const modeOptions = computed(() => modes.map((value) => ({ value, label: t(`route.${value}`) })));
const straightDistance = computed(() =>
  position.value && !props.isOwner && !route.value
    ? t('route.straight', { distance: formatDistance(straightDistanceKm(position.value, target.value), locale.value) })
    : ''
);
const duration = computed(() => {
  if (!route.value) return '';
  const time = travelTime(route.value.seconds);
  return t(time.h ? 'route.hours' : 'route.minutes', time);
});

// Methods
/** Shows the distance without a permission prompt: an allowed device position or the city from the profile. */
async function findPosition() {
  try {
    const permission = await navigator.permissions.query({ name: 'geolocation' });
    if (permission.state === 'granted') position.value = await deviceMapPosition(navigator.geolocation);
  } catch {
    // the profile city below is the fallback.
  }
  position.value ??= cityCoordinates(user.value?.city);
}

function drawStart(point: RoutePoint) {
  if (!L || !map) return;
  startMarker?.remove();
  startMarker = L.circleMarker([point.lat, point.lng], { radius: 8, color: '#ffffff', weight: 3, fillColor: '#4A5D23', fillOpacity: 1 })
    .bindTooltip(t('route.from_here'))
    .addTo(map);
}

async function buildFrom(start: RoutePoint) {
  controller?.abort();
  const current = new AbortController();
  controller = current;
  building.value = true;
  problem.value = '';
  drawStart(start);
  try {
    const built = await buildRoute({
      map: () => map,
      from: start,
      to: target.value,
      mode: mode.value,
      locale: locale.value,
      urlTemplate: config.public.osrmUrl,
      signal: current.signal,
    });
    route.value?.remove();
    route.value = built;
    position.value = start;
  } catch {
    if (!current.signal.aborted) problem.value = 'route.unavailable';
  } finally {
    if (controller === current) building.value = false;
  }
}

async function build() {
  if (route.value && position.value) return buildFrom(position.value);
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
  building.value = false;
}

// Watchers
watch(locale, () => {
  if (route.value && position.value) void buildFrom(position.value);
});

// Lifecycle
onMounted(async () => {
  if (!props.isOwner) void findPosition();
  const imported = await import('leaflet');
  L = ((imported as any).default ?? imported) as typeof import('leaflet');
  if (!element.value) return;
  map = L.map(element.value, { scrollWheelZoom: false }).setView([props.approx.latitude, props.approx.longitude], 14);
  L.tileLayer(config.public.mapTileUrl, { attribution: config.public.mapAttribution, maxZoom: 19 }).addTo(map);
  const circle = L.circle([props.approx.latitude, props.approx.longitude], {
    radius: 300,
    color: '#4A5D23',
    fillColor: '#4A5D23',
    fillOpacity: 0.2,
    weight: 2,
    interactive: false,
  }).addTo(map);
  if (props.exact) {
    L.circleMarker([props.exact.latitude, props.exact.longitude], { radius: 7, color: '#1A2421', fillColor: '#FF8C00', fillOpacity: 1, weight: 2 })
      .bindTooltip(t(locationText.value))
      .addTo(map);
  }
  map.fitBounds(circle.getBounds().pad(0.3));
  if (props.canBuildRoute) map.on('click', (event: import('leaflet').LeafletMouseEvent) => void buildFrom({ lat: event.latlng.lat, lng: event.latlng.lng }));
});
onBeforeUnmount(() => {
  controller?.abort();
  map?.remove();
  map = null;
});
</script>
