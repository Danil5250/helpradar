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
  category: { id: number; name: string };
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
  isOwner: boolean;
  /** Reason of an administrator's decision (hidden, changes requested); the author only. */
  moderationNote: string | null;
}

export class GatheringPageResponseDto {
  items: GatheringResponseDto[];
  page: number;
  pageSize: number;
  hasMore: boolean;
  activeCount: number;
}

export class OwnGatheringsResponseDto {
  items: GatheringResponseDto[];
}

export class GatheringActionResponseDto {
  code: string;
  gathering: GatheringResponseDto;
}
