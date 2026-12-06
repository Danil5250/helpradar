import {
  Body,
  Controller,
  Get,
  Header,
  Headers,
  HttpCode,
  Param,
  Post,
  Req,
  UseGuards,
} from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import type { Request } from 'express';
import type { AuthUser } from '../auth/auth-user';
import { CurrentUser } from '../auth/current-user.decorator';
import {
  IpRateLimit,
  IpRateLimitGuard,
} from '../auth/guards/ip-rate-limit.guard';
import { OptionalSessionGuard } from '../auth/guards/session-auth.guard';
import { CreatePaymentRequestDto } from './dto/create-payment.request.dto';
import {
  CreatePaymentResponseDto,
  PaymentStatusResponseDto,
} from './dto/payment.response.dto';
import { PaymentsService } from './payments.service';

@ApiTags('Payments')
@Controller('payments')
export class PaymentsController {
  constructor(private readonly payments: PaymentsService) {}

  /** Guests may donate too; a signed-in author may not donate to their own gathering. */
  @Post('create')
  @UseGuards(OptionalSessionGuard, IpRateLimitGuard)
  @IpRateLimit(20)
  @ApiOperation({ summary: 'Start a card donation to a gathering (monobank)' })
  create(
    @Body() dto: CreatePaymentRequestDto,
    @CurrentUser() user?: AuthUser,
  ): Promise<CreatePaymentResponseDto> {
    return this.payments.create(dto, user);
  }

  /** The body is a raw Buffer here: see app.setup, the signature covers its exact bytes. */
  @Post('mono-webhook')
  @HttpCode(200)
  @ApiOperation({ summary: 'Receive signed monobank invoice events' })
  async webhook(
    @Req() req: Request,
    @Headers('x-sign') signature?: string,
  ): Promise<{ received: true }> {
    await this.payments.handleWebhook(
      Buffer.isBuffer(req.body) ? req.body : undefined,
      signature,
    );
    return { received: true };
  }

  @Get(':invoiceId/status')
  @UseGuards(IpRateLimitGuard)
  @IpRateLimit(60)
  @Header('Cache-Control', 'no-store')
  @ApiOperation({
    summary:
      'Read the status of an invoice from monobank and sync the donation',
  })
  status(
    @Param('invoiceId') invoiceId: string,
  ): Promise<PaymentStatusResponseDto> {
    return this.payments.syncStatus(invoiceId);
  }
}
