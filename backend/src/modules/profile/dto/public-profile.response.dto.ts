import { Role } from '../../users/enums/role.enum';
import { PublicProfileStatisticsDto } from './profile-statistics.response.dto';

/** Profile identity and current contact details (Sprint 2, profile AC6). The e-mail stays private (SRS). */
export class PublicProfileResponseDto {
  id: number;
  /** Full display name. */
  name: string;
  phoneNumber: string | null;
  /** True when the user has a phone number on file that is withheld by privacy rules (SRS 3.2.15.3). */
  phoneHidden: boolean;
  avatarUrl: string;
  city: string | null;
  role: Role;
  /** Volunteers only. */
  rating: number | null;
  reviewsCount: number;
  /** All-time public activity statistics (SRS 3.2.15.3). */
  statistics: PublicProfileStatisticsDto;
  registeredAt: string;
}
