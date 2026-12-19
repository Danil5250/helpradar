import { DefaultSearchRadiusKm } from '../entities/user.entity';
import { Role } from '../enums/role.enum';

/** Public representation of the signed-in user (never contains the password hash). */
export class UserResponseDto {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  role: Role;
  phoneNumber: string | null;
  city: string | null;
  avatarUrl: string;
  defaultSearchRadiusKm: DefaultSearchRadiusKm;
}
