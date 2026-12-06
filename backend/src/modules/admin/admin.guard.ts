import { CanActivate, ExecutionContext, Injectable } from '@nestjs/common';
import { AppException } from '../../common/errors';
import { AuthenticatedRequest } from '../auth/auth-user';
import { Role } from '../users/enums/role.enum';

/**
 * Runs after SessionAuthGuard. Only administrators get through (SRS 3.2.21.1: HTTP 403 for anyone
 * else); the second-factor endpoints use this guard alone.
 */
@Injectable()
export class AdminRoleGuard implements CanActivate {
  canActivate(context: ExecutionContext): boolean {
    const { user } = context.switchToHttp().getRequest<AuthenticatedRequest>();
    if (!user) throw new AppException('UNAUTHORIZED');
    if (user.role !== Role.Administrator) throw new AppException('FORBIDDEN');
    return true;
  }
}

/** Every admin panel endpoint: an administrator who entered the 6-digit code in this session. */
@Injectable()
export class AdminGuard extends AdminRoleGuard {
  canActivate(context: ExecutionContext): boolean {
    super.canActivate(context);
    const { user } = context.switchToHttp().getRequest<AuthenticatedRequest>();
    if (!user?.adminVerified) throw new AppException('ADMIN_2FA_REQUIRED');
    return true;
  }
}
