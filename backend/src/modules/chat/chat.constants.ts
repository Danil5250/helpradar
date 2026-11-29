/** The channel type is created by the API, so that only the API can open a dialogue between two users. */
export const CHAT_CHANNEL_TYPE = 'helpradar';
/** SRS 3.2.16.2: message text 1-2000 characters. */
export const MAX_MESSAGE_LENGTH = 2000;
export const CHATS_PAGE_SIZE = 30;
/** A search narrows the list to the newest matches; Stream takes a limited number of ids in one filter. */
export const MAX_SEARCH_MATCHES = 100;
/**
 * The only rights a participant has. "-owner" means "only their own": nobody can edit or delete the messages
 * of the other person. There are no moderator or administrator roles in the chat.
 */
export const CHAT_MEMBER_GRANTS = [
  'read-channel',
  'read-channel-members',
  'create-message',
  'create-reply',
  'create-mention',
  'create-message-mark',
  'create-attachment',
  'upload-attachment',
  'add-links',
  'set-message-custom-data',
  'create-reaction',
  'update-message-owner',
  'delete-message-owner',
  'delete-reaction-owner',
  'delete-attachment-owner',
  'send-custom-event',
];
export const CHAT_TOKEN_TTL_SECONDS = 60 * 60;
/** SRS 3.2.17: photos and files up to 10 MB each. The web client keeps the same lists in utils/files.ts. */
export const MAX_CHAT_FILE_BYTES = 10 * 1024 * 1024;
export const CHAT_IMAGE_EXTENSIONS = ['.jpg', '.jpeg', '.png', '.webp'];
export const CHAT_FILE_EXTENSIONS = [
  '.mp4',
  '.webm',
  '.pdf',
  '.doc',
  '.docx',
  '.xls',
  '.xlsx',
  '.txt',
  '.mp3',
];

export const CHAT_IMAGE_TYPES = ['image/jpeg', 'image/png', 'image/webp'];
/** Stream finds the type by the content and ignores the one the browser sent. */
export const CHAT_FILE_TYPES = [
  'video/mp4',
  'video/webm',
  'application/pdf',
  'application/msword',
  'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
  'application/vnd.ms-excel',
  // how Stream sees real .doc and .xls files; they share one container format
  'application/x-ole-storage',
  'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet',
  'text/plain',
  // a .txt note with commas or tabs; the .csv extension itself is not allowed
  'text/csv',
  'text/tab-separated-values',
  'audio/mpeg',
  'audio/mp3',
];

export const chatUserId = (id: number): string => `user-${id}`;

export interface ChatChannelRef {
  subject: 'announcement' | 'gathering';
  subjectId: number;
  userIds: [number, number];
}

/** One dialogue per pair of users and subject; the id carries everything needed to check access. */
export function channelId({
  subject,
  subjectId,
  userIds,
}: ChatChannelRef): string {
  const [first, second] = [...userIds].sort((a, b) => a - b);
  return `${subject}-${subjectId}-${first}-${second}`;
}

export function parseChannelId(id: string): ChatChannelRef | null {
  const match = /^(announcement|gathering)-(\d{1,9})-(\d{1,9})-(\d{1,9})$/.exec(
    id,
  );
  if (!match) return null;
  return {
    subject: match[1] as ChatChannelRef['subject'],
    subjectId: Number(match[2]),
    userIds: [Number(match[3]), Number(match[4])],
  };
}
