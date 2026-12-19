import type { FeedQuery } from '~/utils/feedFilters';
export type AnnouncementType = 'HelpRequest' | 'HelpOffer';
export type AnnouncementStatus = 'Active' | 'InProgress' | 'Completed' | 'Hidden' | 'Closed' | 'Resolved' | 'Deleted';
export type AnnouncementAction = 'edit' | 'close' | 'delete' | 'extend' | 'republish';

export interface Category {
  id: number;
  /** English name. */
  name: string;
  /** Ukrainian name. */
  nameUk: string;
}

export interface Author {
  id: number;
  name: string;
  avatarUrl: string;
  rating: number | null;
}

export interface GeoPoint {
  latitude: number;
  longitude: number;
}

export interface Photo {
  id: number;
  url: string;
}

export interface AnnouncementListItem {
  id: number;
  type: AnnouncementType;
  status: AnnouncementStatus;
  title: string;
  excerpt: string;
  category: Category;
  isUrgent: boolean;
  datePosted: string;
  expiresAt: string;
  distanceKm: number | null;
  author: Author;
  approxLocation: GeoPoint;
  thumbnailUrl: string | null;
}

export interface OwnAnnouncementItem extends AnnouncementListItem {
  viewsCount: number;
  responsesCount: number;
  allowedActions: AnnouncementAction[];
  deleteBlockedByOngoingHelp: boolean;
  republishUntil: string | null;
}

export interface AnnouncementDetails {
  id: number;
  type: AnnouncementType;
  status: AnnouncementStatus;
  title: string;
  description: string;
  category: Category;
  isUrgent: boolean;
  datePosted: string;
  expiresAt: string;
  createdAt: string;
  viewsCount: number;
  responsesCount: number;
  author: Author;
  photos: Photo[];
  approxLocation: GeoPoint;
  isOwner: boolean;
  /** Reason of an administrator's decision; the author only. */
  moderationNote?: string | null;
  exactLocation: (GeoPoint & { address: string | null }) | null;
  canBuildRoute: boolean;
  allowedActions: AnnouncementAction[];
  deleteBlockedByOngoingHelp: boolean;
  republishUntil: string | null;
  canReview: boolean;
}

export interface AnnouncementPage {
  total: number;
  items: AnnouncementListItem[];
  page: number;
  pageSize: number;
  hasMore: boolean;
}

export type AnnouncementSort = 'newest' | 'nearest' | 'urgent';

export type AnnouncementTypeFilter = 'helpOffer' | 'helpRequest';

export interface AnnouncementPayload {
  title: string;
  description: string;
  categoryId: number;
  address?: string;
  latitude?: number;
  longitude?: number;
  expiryDays?: number;
  isUrgent?: boolean;
}

export interface PlaceSuggestion {
  label: string;
  latitude: number;
  longitude: number;
  city: string | null;
  region: string | null;
}

export interface LocationValue {
  address: string;
  latitude: number | null;
  longitude: number | null;
}

export const SEARCH_RADII_KM = [1, 3, 5, 10, 25, 50] as const;
export type SearchRadiusKm = (typeof SEARCH_RADII_KM)[number];

export const DEFAULT_SEARCH_RADII_KM = [1, 5, 10, 25, 50] as const;
export type DefaultSearchRadiusKm = (typeof DEFAULT_SEARCH_RADII_KM)[number];

export interface MapMarker {
  id: number;
  type: AnnouncementType;
  title: string;
  description: string;
  category: Category;
  isUrgent: boolean;
  datePosted: string;
  distanceKm: number;
  approxLocation: GeoPoint;
}

export interface MapBounds {
  north: number;
  south: number;
  east: number;
  west: number;
}

export interface MapQuery extends Partial<MapBounds>, FeedQuery {
  lat: number;
  lng: number;
  radius: number;
  type?: AnnouncementTypeFilter;
  page?: number;
}

export interface MapAnnouncements {
  items: MapMarker[];
  total: number;
  radiusKm: number;
  page: number;
  pageSize: number;
  hasMore: boolean;
}
