import { Body, Controller, Post, UseGuards } from '@nestjs/common';
import { ApiCookieAuth, ApiOperation, ApiTags } from '@nestjs/swagger';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import { SessionAuthGuard } from '../auth/guards/session-auth.guard';
import { ComplaintsService } from './complaints.service';
import { CreateComplaintRequestDto } from './dto/create-complaint.request.dto';

@ApiTags('Complaints')
@Controller('complaints')
export class ComplaintsController {
  constructor(private readonly complaints: ComplaintsService) {}

  /** Signed-in users only (SRS 3.6 item 7: no anonymous interactions). */
  @Post()
  @UseGuards(SessionAuthGuard)
  @ApiCookieAuth()
  @ApiOperation({
    summary:
      'Report an announcement, gathering, user or review (SRS 3.2.7, 3.2.21)',
  })
  async create(
    @CurrentUser() user: AuthUser,
    @Body() dto: CreateComplaintRequestDto,
  ) {
    return { complaint: await this.complaints.create(user, dto) };
  }
}
