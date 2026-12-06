import { Request } from 'express';
import { Role } from '../users/enums/role.enum';

/** The authenticated principal attached to the request by the session guard. */
export interface AuthUser {
  id: number;
  email: string;
  firstName: string;
  lastName: string;
  role: Role;
  isConfirmedEmail: boolean;
  sessionId: string;
  /** Administrators: the second factor was confirmed in this session (SRS 3.2.21.1). */
  adminVerified?: boolean;
}

export interface AuthenticatedRequest extends Request {
  user?: AuthUser;
}
