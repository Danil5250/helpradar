import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { InjectDataSource, InjectRepository } from '@nestjs/typeorm';
import { randomUUID } from 'node:crypto';
import { DataSource, Repository } from 'typeorm';
import { AppException } from '../../common/errors';
import appConfig from '../../config/app.config';
import type { AuthUser } from '../auth/auth-user';
import {
  Gathering,
  GatheringStatus,
} from '../gatherings/entities/gathering.entity';
import { isOpen } from '../gatherings/gatherings.service';
import { isBlocked } from '../users/users.service';
import { CreatePaymentRequestDto } from './dto/create-payment.request.dto';
import {
  CreatePaymentResponseDto,
  PaymentStatusResponseDto,
} from './dto/payment.response.dto';
import {
  GatheringDonation,
  type DonationStatus,
} from './entities/gathering-donation.entity';
import { MonobankApiError, MonobankClient } from './monobank.client';
import type { MonoInvoiceState } from './monobank.types';
import { INVOICE_VALIDITY_SECONDS, UAH_CODE } from './payments.constants';

const INVOICE_ID = /^[\w-]{1,64}$/;

interface AppliedEvent {
  status: DonationStatus;
  modifiedDate: Date;
  failureReason: string | null;
}

@Injectable()
export class PaymentsService {
  private readonly logger = new Logger(PaymentsService.name);

  constructor(
    @InjectRepository(Gathering)
    private readonly gatherings: Repository<Gathering>,
    @InjectRepository(GatheringDonation)
    private readonly donations: Repository<GatheringDonation>,
    @InjectDataSource() private readonly dataSource: DataSource,
    private readonly mono: MonobankClient,
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  async create(
    { gatheringId, amount }: CreatePaymentRequestDto,
    donor?: AuthUser,
  ): Promise<CreatePaymentResponseDto> {
    const gathering = await this.gatherings.findOne({
      where: { id: gatheringId, status: GatheringStatus.Active },
      relations: { user: true },
      select: {
        id: true,
        title: true,
        status: true,
        expiresAt: true,
        user: { id: true, blockedUntil: true },
      },
    });
    if (!gathering || !isOpen(gathering) || isBlocked(gathering.user))
      throw new AppException('GATHERING_UNAVAILABLE');
    if (donor && donor.id === gathering.user.id)
      throw new AppException('PAYMENT_OWN_GATHERING');
    if (!this.mono.isConfigured) throw new AppException('PAYMENT_UNAVAILABLE');

    const donation = await this.donations.save(
      this.donations.create({
        reference: randomUUID(),
        gatheringId,
        amount,
        ccy: UAH_CODE,
        status: 'created',
      }),
    );

    const { monobank } = this.config;
    try {
      const invoice = await this.mono.createInvoice({
        amount: amount * 100,
        ccy: UAH_CODE,
        merchantPaymInfo: {
          reference: donation.reference,
          destination: `Збір: ${gathering.title}`.slice(0, 200),
        },
        redirectUrl: monobank.redirectUrl.replace(
          '{gatheringId}',
          String(gatheringId),
        ),
        ...(monobank.webhookUrl ? { webHookUrl: monobank.webhookUrl } : {}),
        validity: INVOICE_VALIDITY_SECONDS,
      });
      await this.donations.update(donation.id, {
        invoiceId: invoice.invoiceId,
      });
      this.logger.log(
        `Created invoice ${invoice.invoiceId} for gathering ${gatheringId}: ${amount} UAH (reference ${donation.reference})`,
      );
      return { invoiceId: invoice.invoiceId, pageUrl: invoice.pageUrl };
    } catch (error) {
      await this.donations.update(donation.id, {
        status: 'failure',
        failureReason: 'INVOICE_NOT_CREATED',
      });
      if (error instanceof MonobankApiError) {
        this.logger.error(
          `Could not create an invoice for gathering ${gatheringId}: ${error.message}`,
        );
        throw new AppException('PAYMENT_UNAVAILABLE');
      }
      throw error;
    }
  }

  async handleWebhook(
    rawBody: Buffer | undefined,
    xSign: string | undefined,
  ): Promise<void> {
    if (!rawBody?.length || !xSign) {
      this.logger.warn('Rejected a webhook without a body or an X-Sign header');
      throw new AppException('WEBHOOK_SIGNATURE_INVALID');
    }
    let valid: boolean;
    try {
      valid = await this.mono.verifySignature(rawBody, xSign);
    } catch (error) {
      // cannot check the signature now: answer with an error so that monobank retries later
      this.logger.error(
        `Could not check a webhook signature: ${error instanceof Error ? error.message : 'unknown error'}`,
      );
      throw new AppException('PAYMENT_UNAVAILABLE');
    }
    if (!valid) {
      this.logger.warn('Rejected a webhook with an invalid X-Sign signature');
      throw new AppException('WEBHOOK_SIGNATURE_INVALID');
    }
    let event: MonoInvoiceState;
    try {
      event = JSON.parse(rawBody.toString('utf8')) as MonoInvoiceState;
    } catch {
      throw new AppException('BAD_REQUEST');
    }
    this.logger.log(
      `Webhook for invoice ${String(event.invoiceId)}: ${String(event.status)}`,
    );
    await this.apply(event);
  }

  async syncStatus(invoiceId: string): Promise<PaymentStatusResponseDto> {
    if (!INVOICE_ID.test(invoiceId))
      throw new AppException('PAYMENT_NOT_FOUND');
    const known = await this.donations.findOneBy({ invoiceId });
    if (!known) throw new AppException('PAYMENT_NOT_FOUND');
    if (!this.mono.isConfigured) throw new AppException('PAYMENT_UNAVAILABLE');
    let state: MonoInvoiceState;
    try {
      state = await this.mono.getInvoiceStatus(invoiceId);
    } catch (error) {
      if (error instanceof MonobankApiError) {
        this.logger.error(
          `Could not read the status of invoice ${invoiceId}: ${error.message}`,
        );
        throw new AppException('PAYMENT_UNAVAILABLE');
      }
      throw error;
    }
    const donation = await this.apply({ ...state, invoiceId });
    return {
      invoiceId,
      status: (donation ?? known).status,
    };
  }

  /** Applies a monobank event (webhook or status answer) to a donation; see {@link applyStatus}. */
  private async apply(
    event: MonoInvoiceState,
  ): Promise<GatheringDonation | null> {
    if (!event.invoiceId || !INVOICE_ID.test(event.invoiceId)) return null;
    const donation = await this.donations.findOneBy({
      invoiceId: event.invoiceId,
    });
    if (!donation) {
      this.logger.warn(`Unknown invoice ${event.invoiceId}; ignored`);
      return null;
    }
    if (
      event.amount !== donation.amount * 100 ||
      event.ccy !== donation.ccy ||
      (event.reference !== undefined && event.reference !== donation.reference)
    ) {
      this.logger.error(
        `Invoice ${event.invoiceId} does not match donation ${donation.id} (amount, currency or reference); ignored`,
      );
      return donation;
    }
    if (!isStatus(event.status)) {
      this.logger.warn(
        `Invoice ${event.invoiceId} has an unknown status; ignored`,
      );
      return donation;
    }
    const modified = event.modifiedDate ? new Date(event.modifiedDate) : null;
    return this.applyStatus(event.invoiceId, {
      status: event.status,
      modifiedDate:
        modified && !Number.isNaN(modified.getTime()) ? modified : new Date(),
      failureReason:
        event.failureReason?.slice(0, 255) ?? event.errCode ?? null,
    });
  }

  /**
   * One transaction per event, under a row lock, so that parallel deliveries of the same
   * webhook are applied one by one. An event that is not newer than the stored `lastModifiedDate`
   * is ignored. The gathering is credited exactly once, when the donation becomes `success`;
   * a later `reversed` takes the sum back, also once.
   */
  async applyStatus(
    invoiceId: string,
    event: AppliedEvent,
  ): Promise<GatheringDonation | null> {
    return this.dataSource.transaction(async (manager) => {
      const donation = await manager.findOne(GatheringDonation, {
        where: { invoiceId },
        lock: { mode: 'pessimistic_write' },
      });
      if (!donation) return null;
      if (
        donation.lastModifiedDate &&
        event.modifiedDate.getTime() <= donation.lastModifiedDate.getTime()
      ) {
        this.logger.log(
          `Ignored an outdated event for invoice ${invoiceId} (${event.status})`,
        );
        return donation;
      }
      const previous = donation.status;
      // a paid donation can only be reversed; anything else is a stale or odd event
      if (
        previous === 'success' &&
        event.status !== 'success' &&
        event.status !== 'reversed'
      ) {
        this.logger.warn(
          `Ignored ${event.status} for the paid invoice ${invoiceId}`,
        );
        return donation;
      }
      donation.status = event.status;
      if (previous !== 'success' && event.status === 'success')
        donation.paidAt = event.modifiedDate;
      donation.lastModifiedDate = event.modifiedDate;
      donation.failureReason = event.failureReason;
      await manager.save(donation);

      if (previous !== 'success' && event.status === 'success') {
        await manager.increment(
          Gathering,
          { id: donation.gatheringId },
          'cardCollected',
          donation.amount,
        );
        this.logger.log(
          `Invoice ${invoiceId} paid: gathering ${donation.gatheringId} +${donation.amount} UAH`,
        );
      } else if (previous === 'success' && event.status === 'reversed') {
        await manager.decrement(
          Gathering,
          { id: donation.gatheringId },
          'cardCollected',
          donation.amount,
        );
        this.logger.log(
          `Invoice ${invoiceId} reversed: gathering ${donation.gatheringId} -${donation.amount} UAH`,
        );
      }
      return donation;
    });
  }
}

function isStatus(value: unknown): value is DonationStatus {
  return (
    value === 'created' ||
    value === 'processing' ||
    value === 'hold' ||
    value === 'success' ||
    value === 'failure' ||
    value === 'reversed' ||
    value === 'expired'
  );
}
