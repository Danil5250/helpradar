import { Module } from '@nestjs/common';
import { TypeOrmModule } from '@nestjs/typeorm';
import { AuthModule } from '../auth/auth.module';
import { ComplaintsModule } from '../complaints/complaints.module';
import { MailModule } from '../email/mail.module';
import { AdminCategoriesService } from './admin-categories.service';
import { AdminGatheringsService } from './admin-gatherings.service';
import { AdminUsersService } from './admin-users.service';
import { AdminController, AdminTwoFactorController } from './admin.controller';
import { AdminGuard, AdminRoleGuard } from './admin.guard';
import { AuditService } from './audit.service';
import { DashboardService } from './dashboard.service';
import { AdminAuditLog } from './entities/admin-audit-log.entity';
import { ModerationLock } from './entities/moderation-lock.entity';
import { ModerationService } from './moderation.service';
import { TwoFactorService } from './two-factor.service';

/** SRS 3.2.21 - 3.2.23, 3.2.28: the admin panel. */
@Module({
  imports: [
    TypeOrmModule.forFeature([AdminAuditLog, ModerationLock]),
    AuthModule,
    ComplaintsModule,
    MailModule,
  ],
  controllers: [AdminTwoFactorController, AdminController],
  providers: [
    AdminRoleGuard,
    AdminGuard,
    AuditService,
    TwoFactorService,
    ModerationService,
    AdminGatheringsService,
    AdminUsersService,
    AdminCategoriesService,
    DashboardService,
  ],
})
export class AdminModule {}
