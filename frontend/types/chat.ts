import type { UserRole } from '~/composables/useAuth';
import type { GeoPoint } from '~/types/announcement';

export interface ChatSession {
  apiKey: string;
  baseUrl: string | null;
  userId: string;
  token: string;
}

export interface ChatBlockState {
  blockedByMe: boolean;
  blockedByPartner: boolean;
}

export interface ChatList {
  ids: string[];
  hasMore: boolean;
}

export interface ChatContext extends ChatBlockState {
  type: 'announcement' | 'gathering';
  id: number;
  title: string;
  available: boolean;
  isOwner: boolean;
  exactLocation: GeoPoint | null;
}

export interface ChatDialog {
  id: string;
  partnerId: string;
  partnerName: string;
  partnerRole: UserRole | '';
  online: boolean;
  subjectType: string;
  subjectId: number;
  subjectTitle: string;
  preview: string;
  updatedAt: string | null;
  unread: number;
}

export type ChatAttachmentKind = 'image' | 'video' | 'audio' | 'file' | 'call';

export interface ChatAttachmentView {
  kind: ChatAttachmentKind;
  url: string;
  name: string;
  size: number;
  cleaned: boolean;
  callId: string;
}

export interface ChatMessageView {
  id: string;
  text: string;
  mine: boolean;
  deleted: boolean;
  edited: boolean;
  failed: boolean;
  sending: boolean;
  read: boolean;
  createdAt: string;
  attachments: ChatAttachmentView[];
  quoted: { author: string; text: string } | null;
  reactions: { type: string; count: number; mine: boolean }[];
}
