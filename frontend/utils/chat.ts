import type { Channel, LocalMessage } from 'stream-chat';
import type { UserRole } from '~/composables/useAuth';
import type { ChatAttachmentView, ChatDialog, ChatMessageView } from '~/types/chat';

export const CHAT_CHANNEL_TYPE = 'helpradar';
export const CHAT_MESSAGE_MAX = 2000;
export const CHAT_MAX_ATTACHMENTS = 5;
export const REACTIONS: Record<string, string> = { like: '👍', love: '❤️', pray: '🙏', haha: '😂', sad: '😢' };

/** Attachments are written by the other person: only web links may reach `href` and `src`. */
export function safeUrl(value: unknown): string {
  if (typeof value !== 'string') return '';
  try {
    const url = new URL(value);
    const local = url.protocol === 'http:' && url.hostname === 'localhost';
    return url.protocol === 'https:' || local ? url.href : '';
  } catch {
    return '';
  }
}

export function initials(name: string): string {
  return name
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((word) => word.charAt(0).toUpperCase())
    .join('');
}

/** "10:21" today, "Yesterday, 18:02", otherwise the date. */
export function chatTime(iso: string, locale: string, now = new Date()): string {
  const date = new Date(iso);
  const time = date.toLocaleTimeString(locale, { hour: '2-digit', minute: '2-digit', hour12: false });
  const midnight = (value: Date) => new Date(value.getFullYear(), value.getMonth(), value.getDate()).getTime();
  const days = Math.round((midnight(now) - midnight(date)) / 86_400_000);
  if (days <= 0) return time;
  if (days === 1) {
    const word = new Intl.RelativeTimeFormat(locale, { numeric: 'auto' }).format(-1, 'day');
    return `${word.charAt(0).toUpperCase()}${word.slice(1)}, ${time}`;
  }
  return date.toLocaleDateString(locale, { day: '2-digit', month: '2-digit', year: 'numeric' });
}

export function attachmentView(raw: Record<string, any>): ChatAttachmentView | null {
  const size = Number(raw.file_size) || 0;
  const base = { name: String(raw.title ?? raw.fallback ?? ''), size, cleaned: raw.exif_removed === true, callId: '' };
  if (raw.type === 'call') return typeof raw.call_id === 'string' ? { ...base, kind: 'call', url: '', callId: raw.call_id } : null;
  const url = safeUrl(raw.type === 'image' ? raw.image_url : raw.asset_url);
  if (!url) return null;
  const kind = raw.type === 'image' || raw.type === 'video' || raw.type === 'audio' ? raw.type : 'file';
  return { ...base, kind, url };
}

export function dialogView(channel: Channel, myId: string): ChatDialog {
  const data = (channel.data ?? {}) as Record<string, any>;
  const partner = Object.values(channel.state.members).find((member) => member.user?.id !== myId)?.user as Record<string, any> | undefined;
  const last = channel.state.latestMessages.filter((message) => message.type !== 'deleted').at(-1);
  const attachment = last?.attachments?.[0] as Record<string, any> | undefined;
  return {
    id: channel.id ?? '',
    partnerId: partner?.id ?? '',
    partnerName: partner?.name ?? '',
    partnerRole: (partner?.help_role ?? '') as UserRole | '',
    online: partner?.online === true,
    subjectType: String(data.subject_type ?? ''),
    subjectId: Number(data.subject_id) || 0,
    subjectTitle: String(data.subject_title ?? ''),
    preview: last?.text || (attachment ? String(attachment.title ?? attachment.fallback ?? '') : ''),
    updatedAt: last?.created_at ? new Date(last.created_at).toISOString() : null,
    unread: channel.countUnread(),
  };
}

export function messageView(message: LocalMessage, myId: string, partnerReadAt: Date | null): ChatMessageView {
  const own = new Set((message.own_reactions ?? []).map((reaction) => reaction.type));
  const created = new Date(message.created_at);
  return {
    id: message.id,
    text: message.text ?? '',
    mine: message.user?.id === myId,
    deleted: message.type === 'deleted',
    edited: Boolean(message.message_text_updated_at),
    failed: message.status === 'failed',
    sending: message.status === 'sending',
    read: partnerReadAt !== null && partnerReadAt >= created,
    createdAt: created.toISOString(),
    attachments: (message.attachments ?? []).map((item) => attachmentView(item as Record<string, any>)).filter((item) => item !== null),
    quoted: message.quoted_message
      ? { author: message.quoted_message.user?.name ?? '', text: message.quoted_message.text || String(message.quoted_message.attachments?.[0]?.title ?? '') }
      : null,
    reactions: Object.entries(message.reaction_counts ?? {})
      .filter(([type, count]) => type in REACTIONS && count > 0)
      .map(([type, count]) => ({ type, count, mine: own.has(type) })),
  };
}

/** Draws the photo again, which leaves EXIF and GPS data behind, before it goes to the chat storage. */
export async function withoutMetadata(file: File): Promise<File> {
  const bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
  const scale = Math.min(1, 2560 / Math.max(bitmap.width, bitmap.height));
  const canvas = document.createElement('canvas');
  canvas.width = Math.max(1, Math.round(bitmap.width * scale));
  canvas.height = Math.max(1, Math.round(bitmap.height * scale));
  canvas.getContext('2d')?.drawImage(bitmap, 0, 0, canvas.width, canvas.height);
  bitmap.close();
  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, file.type, 0.88));
  // a browser that cannot encode WebP answers with PNG
  if (!blob) throw new Error('The photo cannot be processed');
  const name = blob.type === file.type ? file.name : file.name.replace(/\.[^.]+$/, '.png');
  return new File([blob], name, { type: blob.type });
}

/** Order of the dialogue list; a dialogue without messages goes last. */
export function latestFirst(a: Pick<ChatDialog, 'updatedAt'>, b: Pick<ChatDialog, 'updatedAt'>): number {
  return (b.updatedAt ?? '').localeCompare(a.updatedAt ?? '');
}
