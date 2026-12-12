<template>
  <div class="relative">
    <div
      ref="element"
      class="h-[60vh] min-h-[22rem] w-full rounded-3xl border-2 border-sage z-0"
      role="application"
      :aria-label="t('map_label')"
      data-test="announcements-map"
    />
    <p class="text-sm mt-2 text-sage">{{ t(routeTarget ? 'route.pick_start' : 'map_click_hint') }}</p>
    <div v-if="routeTarget && map" ref="routePanel" class="relative mt-3">
      <button type="button" class="absolute right-5 top-5 z-10" :aria-label="t('route.clear')" @click="routeTarget = null">
        <AppIcon name="close" class="h-5 w-5" />
      </button>
      <AnnouncementRoutePlanner :map="map" :target="routeTarget.approxLocation" :approximate="true" :search-center="searchCenter" />
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { MapMarker } from '~/types/announcement';
import { buttonClasses } from '~/utils/button';
import { groupMapMarkers, expandedMarkerPoints } from '~/utils/map';

import { highlightParts } from '~/utils/feedFilters';

// Props
const props = defineProps<{ query?: string; center: { lat: number; lng: number }; radiusKm: number; markers: MapMarker[] }>();

// Emits
const emit = defineEmits<{ centerChange: [point: { lat: number; lng: number }]; unavailable: [] }>();

// Utils
const { t, locale } = useI18n();
const categoryLabel = useCategoryLabel();
const config = useRuntimeConfig();
const searchCenter = useSearchCenter();

// Data
const element = ref<HTMLElement | null>(null);
const routeTarget = ref<MapMarker | null>(null);
const routePanel = ref<HTMLElement | null>(null);

// Constants
const TILE_ERRORS_BEFORE_FALLBACK = 6;
let L: typeof import('leaflet') | null = null;
let map: import('leaflet').Map | null = null;
let circle: import('leaflet').Circle | null = null;
let centerMarker: import('leaflet').CircleMarker | null = null;
let markerLayer: import('leaflet').LayerGroup | null = null;
let selectedMarkerId: number | null = null;

// Methods
const escapeHtml = (value: string) => value.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;').replace(/'/g, '&#39;');

function highlightedHtml(value: string) {
  return highlightParts(value, props.query)
    .map((part) => (part.match ? `<mark>${escapeHtml(part.text)}</mark>` : escapeHtml(part.text)))
    .join('');
}

function cardHtml(marker: MapMarker): string {
  const type = t(marker.type === 'HelpRequest' ? 'help_request' : 'help_offer');
  return `<div class="font-montserratRegular min-w-[12rem]">
    <p class="text-xs text-sage">${escapeHtml(type)}${marker.isUrgent ? ` · <b class="text-radar">${escapeHtml(t('urgent'))}</b>` : ''}</p>
    <p class="font-montserratMedium text-base my-1 break-words">${highlightedHtml(marker.title)}</p>
    <p class="text-sm text-sage">${escapeHtml(categoryLabel(marker.category))}</p>
    <p class="text-sm mt-1 break-words">${highlightedHtml(marker.description)}</p>
    <p class="text-sm mt-1">${escapeHtml(formatDistance(marker.distanceKm, locale.value))} · ${escapeHtml(timeAgo(marker.datePosted, locale.value))}</p>
    <div class="flex flex-col gap-2 mt-2">
      <button type="button" data-announcement="${marker.id}" class="${buttonClasses('primary', 'sm', true)}">${escapeHtml(t('more_details'))}</button>
      <button type="button" data-route="${marker.id}" class="${buttonClasses('secondary', 'sm', true)}">${escapeHtml(t('route.build'))}</button>
    </div>
  </div>`;
}

function drawMarkers() {
  if (!L || !map || !markerLayer) return;
  const selected = selectedMarkerId;
  markerLayer.clearLayers();
  const groups = groupMapMarkers(props.markers, (point) => map!.latLngToContainerPoint([point.latitude, point.longitude]));
  for (const group of groups) {
    if (group.length === 1 || map.getZoom() >= map.getMaxZoom()) {
      const center = map.latLngToContainerPoint([
        group.reduce((sum, item) => sum + item.approxLocation.latitude, 0) / group.length,
        group.reduce((sum, item) => sum + item.approxLocation.longitude, 0) / group.length,
      ]);
      const expanded = expandedMarkerPoints(center, group.length);
      for (const [index, marker] of group.entries()) {
        const anchor: [number, number] = [marker.approxLocation.latitude, marker.approxLocation.longitude];
        let point = L.latLng(anchor);
        if (group.length > 1) {
          // At maximum zoom, spread overlapping symbols while retaining their public anchors.
          point = map.containerPointToLatLng([expanded[index].x, expanded[index].y]);
          L.polyline([anchor, point], { color: '#5B7065', weight: 1, interactive: false }).addTo(markerLayer);
          L.circleMarker(anchor, { radius: 3, color: '#1A2421', interactive: false }).addTo(markerLayer);
        }
        const layer = L.circleMarker(point, {
          radius: 10,
          color: '#1A2421',
          weight: 2,
          fillColor: marker.type === 'HelpRequest' ? (marker.isUrgent ? '#FF8C00' : '#4A5D23') : '#5B7065',
          fillOpacity: 1,
        })
          .bindPopup(cardHtml(marker), { autoPan: marker.id !== selected })
          .addTo(markerLayer);
        if (marker.id === selected) layer.openPopup();
      }
      continue;
    }
    const lat = group.reduce((sum, item) => sum + item.approxLocation.latitude, 0) / group.length;
    const lng = group.reduce((sum, item) => sum + item.approxLocation.longitude, 0) / group.length;
    const size = group.length < 10 ? 36 : group.length < 100 ? 44 : 52;
    L.marker([lat, lng], {
      icon: L.divIcon({
        className: '',
        html: `<div style="width:${size}px;height:${size}px" class="rounded-full bg-forest text-almost-white font-bold flex items-center justify-center border-4 border-almost-white shadow">${group.length}</div>`,
        iconSize: [size, size],
        iconAnchor: [size / 2, size / 2],
      }),
      title: t('map_cluster', { count: group.length }),
    })
      .on('click', () => {
        if (!L || !map) return;
        map.fitBounds(L.latLngBounds(group.map((item) => [item.approxLocation.latitude, item.approxLocation.longitude] as [number, number])), {
          maxZoom: map.getMaxZoom(),
          padding: [35, 35],
        });
      })
      .addTo(markerLayer);
  }
}

function drawCircle(fit: boolean) {
  if (!L || !map) return;
  const center: [number, number] = [props.center.lat, props.center.lng];
  circle?.remove();
  centerMarker?.remove();
  circle = L.circle(center, { radius: props.radiusKm * 1000, color: '#4A5D23', weight: 2, fillColor: '#4A5D23', fillOpacity: 0.08, interactive: false }).addTo(
    map
  );
  centerMarker = L.circleMarker(center, { radius: 7, color: '#ffffff', weight: 3, fillColor: '#1A2421', fillOpacity: 1 })
    .bindTooltip(t('search_center'))
    .addTo(map);
  if (fit) map.fitBounds(circle.getBounds().pad(0.05));
}

// Watchers
watch(() => props.markers, drawMarkers);
watch(
  () => props.markers,
  (markers) => {
    if (!routeTarget.value) return;
    const current = markers.find((marker) => marker.id === routeTarget.value?.id);
    if (!current) routeTarget.value = null;
    else if (
      current.approxLocation.latitude !== routeTarget.value.approxLocation.latitude ||
      current.approxLocation.longitude !== routeTarget.value.approxLocation.longitude
    )
      routeTarget.value = current;
  }
);
watch(locale, drawMarkers);
watch(
  () => [props.center.lat, props.center.lng, props.radiusKm],
  () => drawCircle(true)
);

// Lifecycle
onMounted(async () => {
  try {
    const imported = await import('leaflet');
    L = (imported as any).default ?? imported;
  } catch {
    emit('unavailable');
    return;
  }
  if (!element.value || !L) return;
  map = L.map(element.value, { worldCopyJump: true, minZoom: 3, maxZoom: 19 }).setView([props.center.lat, props.center.lng], 11);
  let tileErrors = 0;
  let tilesLoaded = false;
  L.tileLayer(config.public.mapTileUrl, { attribution: config.public.mapAttribution, maxZoom: 19 })
    .on('tileload', () => (tilesLoaded = true))
    .on('tileerror', () => {
      tileErrors += 1;
      if (!tilesLoaded && tileErrors >= TILE_ERRORS_BEFORE_FALLBACK) emit('unavailable');
    })
    .addTo(map);
  markerLayer = L.layerGroup().addTo(map);
  map.on('zoomend', drawMarkers);
  map.on('click', (event: import('leaflet').LeafletMouseEvent) => {
    if (!routeTarget.value) emit('centerChange', { lat: event.latlng.lat, lng: event.latlng.lng });
  });
  map.on('popupopen', (event: import('leaflet').PopupEvent) => {
    const popup = event.popup.getElement();
    const details = popup?.querySelector<HTMLButtonElement>('[data-announcement]');
    const routeButton = popup?.querySelector<HTMLButtonElement>('[data-route]');
    selectedMarkerId = details ? Number(details.dataset.announcement) : null;
    details?.addEventListener('click', () => navigateTo(`/main/announcement/${details.dataset.announcement}`));
    routeButton?.addEventListener('click', () => {
      routeTarget.value = props.markers.find((marker) => marker.id === Number(routeButton.dataset.route)) ?? null;
      void nextTick(() => routePanel.value?.scrollIntoView({ behavior: 'smooth', block: 'nearest' }));
    });
  });
  map.on('popupclose', () => {
    selectedMarkerId = null;
  });
  drawCircle(true);
  drawMarkers();
});
onBeforeUnmount(() => {
  map?.remove();
  map = null;
});
</script>
