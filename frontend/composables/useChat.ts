import type { Channel, Event, StreamChat } from 'stream-chat';
import type { ChatBlockState, ChatContext, ChatList, ChatSession } from '~/types/chat';
import { withKnownType } from '~/utils/files';
import { CHAT_CHANNEL_TYPE, withoutMetadata } from '~/utils/chat';

// the connection is shared by the page and the header, and is not reactive itself: `version` marks its changes.
let client: StreamChat | null = null;
let connecting: Promise<StreamChat> | null = null;
let connectedAs: number | null = null;

export type ChatStatus = 'off' | 'connecting' | 'online' | 'offline' | 'failed';

export const useChat = () => {
  const { user } = useAuth();
  const version = useState('chat.version', () => 0);
  const unread = useState('chat.unread', () => 0);
  const status = useState<ChatStatus>('chat.status', () => 'off');

  const session = (): Promise<ChatSession> => apiFetch('/chat/session', { method: 'POST' });

  function onEvent(event: Event) {
    if (event.type === 'connection.changed') status.value = event.online ? 'online' : 'offline';
    if (event.total_unread_count !== undefined) unread.value = event.total_unread_count;
    version.value += 1;
  }

  async function connect(): Promise<StreamChat> {
    const id = user.value?.id;
    if (!id) throw new Error('Not signed in');
    if (connectedAs !== null && connectedAs !== id) await disconnect();
    connectedAs = id;
    connecting ??= (async () => {
      status.value = 'connecting';
      const first = await session();
      const { StreamChat: Stream } = await import('stream-chat');
      const created = new Stream(first.apiKey, { timeout: 15_000 });
      if (first.baseUrl) created.setBaseURL(first.baseUrl);
      let token: string | null = first.token;
      created.on(onEvent);
      const me = await created.connectUser({ id: first.userId }, async () => {
        // the first token is already here; later calls mean that it has expired
        const next = token ?? (await session()).token;
        token = null;
        return next;
      });
      if (connectedAs !== id) {
        await created.disconnectUser();
        throw new Error('The user has changed');
      }
      client = created;
      unread.value = (me && me.me?.total_unread_count) || 0;
      status.value = 'online';
      return created;
    })();
    try {
      return await connecting;
    } catch (error) {
      connecting = null;
      status.value = 'failed';
      throw error;
    }
  }

  async function disconnect(): Promise<void> {
    const current = client;
    client = null;
    connecting = null;
    connectedAs = null;
    unread.value = 0;
    status.value = 'off';
    await current?.disconnectUser().catch(() => undefined);
  }

  /** The search and the filter are done by the API; the dialogues themselves come from Stream with live updates. */
  const list = (query: { search?: string; unread?: boolean; page: number }, signal?: AbortSignal): Promise<ChatList> =>
    apiFetch('/chat/channels', { query: { ...query, search: query.search || undefined, unread: query.unread ? 'true' : undefined }, signal });

  async function dialogs(ids: string[]): Promise<Channel[]> {
    const stream = await connect();
    if (!ids.length) return [];
    return stream.queryChannels({ type: CHAT_CHANNEL_TYPE, id: { $in: ids }, members: { $in: [stream.userID ?? ''] } }, [{ last_message_at: -1 }], {
      watch: true,
      state: true,
      presence: true,
      limit: 30,
    });
  }

  async function dialog(id: string): Promise<Channel> {
    const channel = (await connect()).channel(CHAT_CHANNEL_TYPE, id);
    await channel.watch({ presence: true });
    return channel;
  }

  /** Photos lose their metadata here, so the original never leaves the device. */
  async function upload(channel: Channel, source: File, onProgress: (percent: number) => void): Promise<Record<string, unknown>> {
    const file = withKnownType(source);
    const image = file.type.startsWith('image/');
    const ready = image ? await withoutMetadata(file) : file;
    const config = { onUploadProgress: ({ loaded, total }: { loaded: number; total?: number }) => onProgress(total ? Math.round((loaded / total) * 100) : 0) };
    const result = image
      ? await channel.sendImage(ready, ready.name, ready.type, undefined, config)
      : await channel.sendFile(ready, ready.name, ready.type, undefined, config);
    const base = { title: ready.name, file_size: ready.size, mime_type: ready.type };
    if (image) return { ...base, type: 'image', image_url: result.file, fallback: ready.name, exif_removed: true };
    const type = file.type.startsWith('video/') ? 'video' : file.type.startsWith('audio/') ? 'audio' : 'file';
    return { ...base, type, asset_url: result.file };
  }

  return {
    version,
    unread,
    status,
    session,
    connect,
    disconnect,
    list,
    dialogs,
    dialog,
    upload,
    setBlocked: (id: string, blocked: boolean): Promise<ChatBlockState> => apiFetch(`/chat/channels/${id}/block`, { method: blocked ? 'POST' : 'DELETE' }),
    askAuthor: async (gatheringId: number, userId: number): Promise<string> =>
      (await apiFetch<{ channelId: string }>('/chat/channels', { method: 'POST', body: { gatheringId, userId } })).channelId,
    open: async (announcementId: number, userId: number): Promise<string> =>
      (await apiFetch<{ channelId: string }>('/chat/channels', { method: 'POST', body: { announcementId, userId } })).channelId,
    context: (id: string): Promise<ChatContext> => apiFetch(`/chat/channels/${id}`),
  };
};
