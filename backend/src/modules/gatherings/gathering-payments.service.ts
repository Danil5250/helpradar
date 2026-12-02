import { Inject, Injectable } from '@nestjs/common';
import { InjectRepository } from '@nestjs/typeorm';
import Stripe from 'stripe';
import { Not, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import appConfig, { type AppConfig } from '../../config/app.config';
import { isBlocked } from '../users/users.service';
import { CreateCheckoutRequestDto } from './dto/create-checkout.request.dto';
import {
  GatheringDonation,
  type DonationStatus,
} from './entities/gathering-donation.entity';
import { Gathering, GatheringStatus } from './entities/gathering.entity';

@Injectable()
export class GatheringPaymentsService {
  constructor(
    @InjectRepository(Gathering)
    private readonly gatherings: Repository<Gathering>,
    @InjectRepository(GatheringDonation)
    private readonly donations: Repository<GatheringDonation>,
    @Inject(appConfig.KEY) private readonly config: AppConfig,
    @Inject(Stripe) private readonly stripe: Stripe | null,
  ) {}

  accountFor(authorId: number): string | undefined {
    if (this.stripe && this.config.stripe.webhookSecret)
      return this.config.stripe.accounts[authorId];
  }

  async checkout(
    id: number,
    { amount, attemptId }: CreateCheckoutRequestDto,
  ): Promise<{ url: string }> {
    const gathering = await this.gatherings.findOne({
      where: { id, status: GatheringStatus.Active },
      relations: { user: true },
      select: {
        id: true,
        title: true,
        userId: true,
        user: { id: true, blockedUntil: true },
      },
    });
    if (!gathering || isBlocked(gathering.user))
      throw new AppException('GATHERING_UNAVAILABLE');
    const accountId = this.accountFor(gathering.userId);
    if (!this.stripe || !accountId)
      throw new AppException('PAYMENT_UNAVAILABLE');
    const returnUrl = `${this.config.appUrl}/gatherings/${id}`;
    let session: Stripe.Checkout.Session;
    try {
      session = await this.stripe.checkout.sessions.create(
        {
          mode: 'payment',
          allowed_payment_method_types: ['card'],
          adaptive_pricing: { enabled: false },
          submit_type: 'donate',
          line_items: [
            {
              quantity: 1,
              price_data: {
                currency: 'uah',
                unit_amount: amount * 100,
                product_data: { name: gathering.title },
              },
            },
          ],
          client_reference_id: String(id),
          success_url: `${returnUrl}?session_id={CHECKOUT_SESSION_ID}`,
          cancel_url: `${returnUrl}?checkout=canceled`,
        },
        {
          stripeAccount: accountId,
          idempotencyKey: `gathering-${id}-${attemptId}`,
        },
      );
    } catch (error) {
      if (error instanceof Stripe.errors.StripeError)
        throw new AppException('PAYMENT_UNAVAILABLE');
      throw error;
    }
    if (!session.url) throw new AppException('PAYMENT_UNAVAILABLE');
    // Persist before exposing the URL. Concurrent retries can return the same Stripe session.
    await this.donations
      .createQueryBuilder()
      .insert()
      .values({ sessionId: session.id, gatheringId: id, accountId, amount })
      .orIgnore()
      .execute();
    return { url: session.url };
  }

  async receipt(
    gatheringId: number,
    sessionId: string,
  ): Promise<{ status: DonationStatus }> {
    const donation = await this.donations.findOne({
      where: { gatheringId, sessionId },
      select: { status: true },
    });
    if (!donation) throw new AppException('NOT_FOUND');
    return { status: donation.status };
  }

  async webhook(
    body: Buffer | undefined,
    signature: string | undefined,
  ): Promise<void> {
    if (!this.stripe || !this.config.stripe.webhookSecret)
      throw new AppException('PAYMENT_UNAVAILABLE');
    if (!body || !signature) throw new AppException('BAD_REQUEST');
    let event: Stripe.Event;
    try {
      event = this.stripe.webhooks.constructEvent(
        body,
        signature,
        this.config.stripe.webhookSecret,
      );
    } catch {
      throw new AppException('BAD_REQUEST');
    }
    if (
      event.type !== 'checkout.session.completed' &&
      event.type !== 'checkout.session.async_payment_succeeded' &&
      event.type !== 'checkout.session.async_payment_failed' &&
      event.type !== 'checkout.session.expired'
    )
      return;
    const session = event.data.object;
    if (
      !event.account ||
      session.mode !== 'payment' ||
      session.currency !== 'uah' ||
      !session.amount_total ||
      session.amount_total % 100 !== 0
    )
      return;

    const failed =
      event.type === 'checkout.session.async_payment_failed' ||
      event.type === 'checkout.session.expired';
    if (!failed && session.payment_status !== 'paid') return;
    // A paid session is final, even when Stripe retries older events out of order.
    await this.donations.update(
      {
        sessionId: session.id,
        accountId: event.account,
        amount: session.amount_total / 100,
        status: Not('paid'),
      },
      { status: failed ? 'failed' : 'paid' },
    );
  }
}
