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
    <AnnouncementRoutePlanner v-if="canBuildRoute && map" :map="map" :target="exact ?? approx" :approximate="!exact" :search-center="searchCenter" />
  </div>
</template>

<script setup lang="ts">
import type { GeoPoint } from '~/types/announcement';
import { deviceMapPosition } from '~/utils/map';
import { straightDistanceKm, type RoutePoint } from '~/utils/routing';

const props = withDefaults(defineProps<{ approx: GeoPoint; exact?: GeoPoint | null; isOwner?: boolean; canBuildRoute?: boolean }>(), {
  exact: null,
  isOwner: false,
  canBuildRoute: false,
});
const { user } = useAuth();
const { t, locale } = useI18n();
const config = useRuntimeConfig();
const searchCenter = useSearchCenter();
const element = ref<HTMLElement | null>(null);
const map = shallowRef<import('leaflet').Map | null>(null);
const position = ref<RoutePoint | null>(null);

const locationText = computed(() => (props.exact ? (props.isOwner ? 'exact_location' : 'route.exact_location_open') : 'approximate_area'));
const target = computed<RoutePoint>(() => {
  const point = props.exact ?? props.approx;
  return { lat: point.latitude, lng: point.longitude };
});
const straightDistance = computed(() => {
  const origin = searchCenter.value ?? position.value;
  return origin && !props.isOwner ? t('route.straight', { distance: formatDistance(straightDistanceKm(origin, target.value), locale.value) }) : '';
});

async function findPosition() {
  try {
    const permission = await navigator.permissions.query({ name: 'geolocation' });
    if (permission.state === 'granted') position.value = await deviceMapPosition(navigator.geolocation);
  } catch {
    // The profile city remains the fallback.
  }
  position.value ??= cityCoordinates(user.value?.city);
}

onMounted(async () => {
  if (!props.isOwner && !searchCenter.value) void findPosition();
  const imported = await import('leaflet');
  const L = ((imported as any).default ?? imported) as typeof import('leaflet');
  if (!element.value) return;
  const created = L.map(element.value, { scrollWheelZoom: false }).setView([props.approx.latitude, props.approx.longitude], 14);
  L.tileLayer(config.public.mapTileUrl, { attribution: config.public.mapAttribution, maxZoom: 19 }).addTo(created);
  const circle = L.circle([props.approx.latitude, props.approx.longitude], {
    radius: 700,
    color: '#4A5D23',
    fillColor: '#4A5D23',
    fillOpacity: 0.2,
    weight: 2,
    interactive: false,
  }).addTo(created);
  if (props.exact) {
    L.circleMarker([props.exact.latitude, props.exact.longitude], { radius: 7, color: '#1A2421', fillColor: '#FF8C00', fillOpacity: 1, weight: 2 })
      .bindTooltip(t(locationText.value))
      .addTo(created);
  }
  created.fitBounds(circle.getBounds().pad(0.3));
  map.value = created;
});
onBeforeUnmount(() => {
  map.value?.remove();
  map.value = null;
});
</script>
