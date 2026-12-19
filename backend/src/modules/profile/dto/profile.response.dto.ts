import { DefaultSearchRadiusKm } from '../../users/entities/user.entity';
import { Role } from '../../users/enums/role.enum';
import { SupportType } from '../../users/enums/support-type.enum';

/** The signed-in user's own profile (SRS 3.2.12). */
export class ProfileResponseDto {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  /** New address waiting for confirmation; the old one stays active until then. */
  pendingEmail: string | null;
  role: Role;
  phoneNumber: string | null;
  avatarUrl: string;
  city: string | null;
  region: string | null;
  /** Persons in need only. */
  street: string | null;
  aboutMe: string;
  /** Volunteers only: types of help they are ready to provide. */
  supports: SupportType[];
  /** Volunteers only: average rating (0 while there are no reviews). */
  rating: number | null;
  reviewsCount: number;
  /** Set when a self-service deletion request is waiting on a retention hold (SRS 3.2.22.5). */
  deletionRequestedAt: string | null;
  /** SRS 3.2.12.3(b): non-mandatory e-mail notifications opt-in. */
  emailNotificationsEnabled: boolean;
  /** SRS 3.2.12.3(d): preferred language for UI and automated e-mails. */
  preferredLanguage: 'uk' | 'en';
  /** SRS 3.2.12.3(a): reveal phone number to confirmed active help partner. */
  showPhoneToConfirmedPartner: boolean;
  /** SRS 3.2.12.3(c): default search radius in km. */
  defaultSearchRadiusKm: DefaultSearchRadiusKm;
  createdAt: string;
}
