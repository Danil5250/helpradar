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
  type RawBodyRequest,
} from '@nestjs/common';
import { ApiOperation, ApiTags } from '@nestjs/swagger';
import type { Request } from 'express';
import { IpRateLimitGuard } from '../auth/guards/ip-rate-limit.guard';
import { CreateCheckoutRequestDto } from './dto/create-checkout.request.dto';
import { GatheringPaymentsService } from './gathering-payments.service';
import { ParseGatheringIdPipe } from './parse-gathering-id.pipe';

@ApiTags('Gathering payments')
@Controller()
export class GatheringPaymentsController {
  constructor(private readonly payments: GatheringPaymentsService) {}

  @Post('gatherings/:id/checkout')
  @UseGuards(IpRateLimitGuard)
  @ApiOperation({ summary: 'Start a card donation through Stripe Checkout' })
  checkout(
    @Param('id', ParseGatheringIdPipe) id: number,
    @Body() dto: CreateCheckoutRequestDto,
  ) {
    return this.payments.checkout(id, dto);
  }

  @Get('gatherings/:id/checkout/:sessionId')
  @Header('Cache-Control', 'no-store')
  @ApiOperation({ summary: 'Check whether Stripe has confirmed this donation' })
  receipt(
    @Param('id', ParseGatheringIdPipe) id: number,
    @Param('sessionId') sessionId: string,
  ) {
    return this.payments.receipt(id, sessionId);
  }

  @Post('payments/stripe/webhook')
  @HttpCode(200)
  @ApiOperation({ summary: 'Receive signed Stripe Connect events' })
  async webhook(
    @Req() req: RawBodyRequest<Request>,
    @Headers('stripe-signature') signature?: string,
  ) {
    await this.payments.webhook(req.rawBody, signature);
    return { received: true };
  }
}
