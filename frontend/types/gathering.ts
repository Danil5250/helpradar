import type { Author, Category, Photo } from '~/types/announcement';

/** Hidden: suspended by an administrator (only the author sees it). */
export type GatheringStatus = 'Active' | 'Closed' | 'Hidden';
export type GatheringSort = 'newest' | 'urgent';
export type DonationStatus = 'created' | 'processing' | 'hold' | 'success' | 'failure' | 'reversed' | 'expired';

export interface Gathering {
  id: number;
  title: string;
  description: string;
  whoNeedsHelp: string;
  whereSpent: string;
  goal: number;
  collected: number;
  cardCollected: number;
  cardPaymentsEnabled: boolean;
  jarUrl: string;
  isUrgent: boolean;
  status: GatheringStatus;
  category: Category;
  author: Author;
  photos: Photo[];
  report: string | null;
  reportPhotos: Photo[];
  createdAt: string;
  closedAt: string | null;
  isOwner: boolean;
  /** Reason of an administrator's decision; the author only. */
  moderationNote?: string | null;
}

export interface GatheringPayload {
  title: string;
  description: string;
  whoNeedsHelp: string;
  whereSpent: string;
  categoryId: number;
  goal: number;
  collected: number;
  jarUrl: string;
  isUrgent: boolean;
}

export interface GatheringPage {
  items: Gathering[];
  page: number;
  hasMore: boolean;
  activeCount: number;
}
