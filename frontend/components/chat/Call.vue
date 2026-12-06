<template>
  <div class="fixed inset-0 z-50 bg-charcoal/90 flex flex-col p-4" role="dialog" aria-modal="true" :aria-label="t('chat.video_call')" data-test="call">
    <p class="text-almost-white text-center py-2" role="status">
      {{ t(remote.length ? 'chat.call_connected' : 'chat.call_waiting', { name: partnerName }) }}
    </p>
    <p v-if="problem" class="self-center mb-2 border-l-4 border-radar bg-almost-white rounded-r-lg px-3 py-2" role="alert" data-test="call-problem">
      {{ t(problem) }}
    </p>
    <div ref="stage" class="relative flex-1 min-h-0 grid gap-3" :class="remote.length > 1 ? 'md:grid-cols-2' : ''">
      <div v-for="participant in remote" :key="participant.sessionId" class="relative min-h-0 rounded-3xl overflow-hidden bg-charcoal">
        <video :data-video="participant.sessionId" class="w-full h-full object-contain" autoplay playsinline />
        <p
          v-if="!hasVideo(participant)"
          class="absolute inset-0 flex items-center justify-center bg-charcoal text-almost-white text-center p-4"
          data-test="call-no-camera"
        >
          {{ t('chat.camera_is_off', { name: partnerName }) }}
        </p>
        <audio :data-audio="participant.sessionId" autoplay />
      </div>
      <div
        v-if="local"
        :key="local.sessionId"
        class="absolute bottom-3 right-3 w-32 md:w-56 aspect-video rounded-2xl overflow-hidden border-2 border-almost-white bg-charcoal"
      >
        <video :data-video="local.sessionId" class="w-full h-full object-cover" autoplay playsinline muted />
        <p v-if="!hasVideo(local)" class="absolute inset-0 flex items-center justify-center bg-charcoal text-almost-white text-sm text-center p-2">
          {{ t('chat.own_camera_off') }}
        </p>
      </div>
    </div>
    <div class="flex flex-wrap justify-center gap-3 pt-4">
      <AppButton variant="inverse" :aria-pressed="micOn" :disabled="!call" @click="toggle('microphone')">{{
        t(micOn ? 'chat.mic_off' : 'chat.mic_on')
      }}</AppButton>
      <AppButton variant="inverse" :aria-pressed="cameraOn" :disabled="!call" @click="toggle('camera')">{{
        t(cameraOn ? 'chat.camera_off' : 'chat.camera_on')
      }}</AppButton>
      <AppButton data-test="call-leave" @click="emit('close')">{{ t('chat.call_leave') }}</AppButton>
    </div>
  </div>
</template>

<script setup lang="ts">
// Imports
import type { Call, StreamVideoClient, StreamVideoParticipant } from '@stream-io/video-client';

// Props
const props = defineProps<{ callId: string; partnerName: string }>();

// Emits
const emit = defineEmits<{ close: [] }>();

// Composables
const chat = useChat();
const { user } = useAuth();

// Utils
const { t } = useI18n();

// Data
const stage = ref<HTMLElement | null>(null);
const call = shallowRef<Call | null>(null);
const participants = shallowRef<StreamVideoParticipant[]>([]);
const micOn = ref(false);
const cameraOn = ref(false);
const problem = ref('');

// Constants
let client: StreamVideoClient | null = null;
let closed = false;
const subscriptions: { unsubscribe: () => void }[] = [];
const bound = new Map<HTMLElement, (() => void) | undefined>();

// Computed
const local = computed(() => participants.value.find((participant) => participant.isLocalParticipant));
const remote = computed(() => participants.value.filter((participant) => !participant.isLocalParticipant));

// Methods
/** Value 2 is the video track of the camera in the Stream protocol (TrackType.VIDEO). */
function hasVideo(participant: StreamVideoParticipant): boolean {
  return participant.publishedTracks.includes(2);
}

function deviceProblem(error: unknown): string {
  const name = (error as Error | undefined)?.name;
  if (name === 'NotAllowedError' || name === 'SecurityError') return 'chat.device_denied';
  if (name === 'NotReadableError' || name === 'AbortError') return 'chat.device_busy';
  if (name === 'NotFoundError' || name === 'OverconstrainedError') return 'chat.device_missing';
  return 'chat.device_failed';
}

/** Connects the tracks to the new elements and releases the removed ones. */
function bind() {
  if (!call.value || !stage.value) return;
  for (const [element, release] of bound) {
    if (element.isConnected) continue;
    release?.();
    bound.delete(element);
  }
  for (const element of stage.value.querySelectorAll<HTMLVideoElement>('[data-video]')) {
    if (!bound.has(element)) bound.set(element, call.value.bindVideoElement(element, element.dataset.video ?? '', 'videoTrack'));
  }
  for (const element of stage.value.querySelectorAll<HTMLAudioElement>('[data-audio]')) {
    if (!bound.has(element)) bound.set(element, call.value.bindAudioElement(element, element.dataset.audio ?? ''));
  }
}

async function join() {
  const session = await chat.session();
  const { StreamVideoClient: Video } = await import('@stream-io/video-client');
  if (closed) return;
  client = new Video({
    apiKey: session.apiKey,
    user: { id: session.userId, name: user.value?.firstName },
    token: session.token,
    tokenProvider: async () => (await chat.session()).token,
  });
  const joined = client.call('default', props.callId);
  call.value = joined;
  subscriptions.push(
    joined.state.participants$.subscribe((list) => (participants.value = list)),
    joined.microphone.state.status$.subscribe((status) => (micOn.value = status === 'enabled')),
    joined.camera.state.status$.subscribe((status) => (cameraOn.value = status === 'enabled'))
  );
  await joined.join({ create: true, maxJoinRetries: 2 });
  if (closed) return release();
  // without a camera or a microphone the call goes on with what is available, but the person is told why
  const devices = await Promise.allSettled([joined.camera.enable(), joined.microphone.enable()]);
  const failed = devices.find((device) => device.status === 'rejected');
  if (failed) problem.value = deviceProblem(failed.reason);
  if (closed) await release();
}

async function release() {
  for (const subscription of subscriptions.splice(0)) subscription.unsubscribe();
  for (const stop of bound.values()) stop?.();
  bound.clear();
  await Promise.allSettled([call.value?.camera.disable(), call.value?.microphone.disable()]);
  await call.value?.leave().catch(() => undefined);
  await client?.disconnectUser().catch(() => undefined);
}

async function toggle(device: 'microphone' | 'camera') {
  problem.value = '';
  try {
    await call.value?.[device].toggle();
  } catch (error) {
    problem.value = deviceProblem(error);
  }
}

// Watchers
watch(participants, async () => {
  await nextTick();
  bind();
});

// Lifecycle
onMounted(async () => {
  try {
    await join();
  } catch {
    problem.value = 'chat.call_failed';
  }
});
onBeforeUnmount(() => {
  closed = true;
  void release();
});
</script>
