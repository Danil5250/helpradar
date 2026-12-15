import { GatheringStatus } from '../entities/gathering.entity';

export class GatheringPhotoResponseDto {
  id: number;
  url: string;
}

export class GatheringResponseDto {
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
  category: { id: number; name: string; nameUk: string };
  author: {
    id: number;
    name: string;
    avatarUrl: string;
    rating: number | null;
  };
  photos: GatheringPhotoResponseDto[];
  report: string | null;
  reportPhotos: GatheringPhotoResponseDto[];
  createdAt: string;
  closedAt: string | null;
  /** End of the gathering (SRS 3.2.25); an active one is extended before it. */
  expiresAt: string;
  isOwner: boolean;
  /** Reason of an administrator's decision (hidden, changes requested); the author only. */
  moderationNote: string | null;
}

export class GatheringPageResponseDto {
  items: GatheringResponseDto[];
  page: number;
  pageSize: number;
  hasMore: boolean;
  total: number;
  activeCount: number;
}

export class OwnGatheringsResponseDto {
  items: GatheringResponseDto[];
}

export class GatheringActionResponseDto {
  code: string;
  gathering: GatheringResponseDto;
}
