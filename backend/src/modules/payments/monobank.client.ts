import { Inject, Injectable, Logger } from '@nestjs/common';
import type { ConfigType } from '@nestjs/config';
import { createPublicKey, verify, type KeyObject } from 'node:crypto';
import appConfig from '../../config/app.config';
import { PUBKEY_REFRESH_INTERVAL_MS } from './payments.constants';
import type {
  MonoCreateInvoiceRequest,
  MonoCreateInvoiceResponse,
  MonoErrorBody,
  MonoInvoiceState,
} from './monobank.types';

/** An unsuccessful call to monobank. Its message never contains the merchant token. */
export class MonobankApiError extends Error {
  constructor(
    readonly httpStatus: number,
    readonly errCode: string | undefined,
    errText: string | undefined,
  ) {
    super(
      `monobank responded with HTTP ${httpStatus}${errCode ? ` (${errCode})` : ''}${errText ? `: ${errText}` : ''}`,
    );
    this.name = 'MonobankApiError';
  }
}

/** The only place that talks to the Plata by mono acquiring API and holds `X-Token`. */
@Injectable()
export class MonobankClient {
  private static readonly TIMEOUT_MS = 10_000;
  private readonly logger = new Logger(MonobankClient.name);
  private publicKey: KeyObject | null = null;
  private lastKeyDownloadAt = 0;
  private keyDownload: Promise<void> | null = null;

  constructor(
    @Inject(appConfig.KEY)
    private readonly config: ConfigType<typeof appConfig>,
  ) {}

  get isConfigured(): boolean {
    return this.config.monobank.token !== '';
  }

  createInvoice(
    body: MonoCreateInvoiceRequest,
  ): Promise<MonoCreateInvoiceResponse> {
    return this.request('POST', '/api/merchant/invoice/create', body);
  }

  getInvoiceStatus(invoiceId: string): Promise<MonoInvoiceState> {
    return this.request(
      'GET',
      `/api/merchant/invoice/status?invoiceId=${encodeURIComponent(invoiceId)}`,
    );
  }

  /**
   * Checks the ECDSA (SHA-256) signature of a webhook against its raw body. The public key is
   * cached in memory; it is downloaded again only after a failed check (the key may have been
   * rotated), and then at most once per PUBKEY_REFRESH_INTERVAL_MS so that forged requests cannot
   * make us flood monobank.
   */
  async verifySignature(rawBody: Buffer, xSign: string): Promise<boolean> {
    if (!this.publicKey) await this.downloadPublicKey();
    if (this.matches(rawBody, xSign)) return true;
    if (Date.now() - this.lastKeyDownloadAt < PUBKEY_REFRESH_INTERVAL_MS)
      return false;
    await this.downloadPublicKey();
    return this.matches(rawBody, xSign);
  }

  private matches(rawBody: Buffer, xSign: string): boolean {
    if (!this.publicKey) return false;
    try {
      return verify(
        'sha256',
        rawBody,
        this.publicKey,
        Buffer.from(xSign, 'base64'),
      );
    } catch {
      return false;
    }
  }

  private downloadPublicKey(): Promise<void> {
    // concurrent webhooks share one download
    this.keyDownload ??= this.fetchPublicKey().finally(() => {
      this.keyDownload = null;
    });
    return this.keyDownload;
  }

  private async fetchPublicKey(): Promise<void> {
    this.lastKeyDownloadAt = Date.now();
    const { key } = await this.request<{ key: string }>(
      'GET',
      '/api/merchant/pubkey',
    );
    // the key arrives as base64 of a PEM document
    this.publicKey = createPublicKey(Buffer.from(key, 'base64').toString());
    this.logger.log('Downloaded the monobank webhook public key');
  }

  private async request<T>(
    method: 'GET' | 'POST',
    path: string,
    body?: unknown,
  ): Promise<T> {
    let response: Response;
    try {
      response = await fetch(`${this.config.monobank.apiUrl}${path}`, {
        method,
        headers: {
          'X-Token': this.config.monobank.token,
          Accept: 'application/json',
          ...(body === undefined ? {} : { 'Content-Type': 'application/json' }),
        },
        ...(body === undefined ? {} : { body: JSON.stringify(body) }),
        signal: AbortSignal.timeout(MonobankClient.TIMEOUT_MS),
      });
    } catch (error) {
      // the message of a network error cannot hold the token, but keep the log free of details
      throw new MonobankApiError(
        0,
        undefined,
        error instanceof Error ? error.name : 'network error',
      );
    }
    const text = await response.text();
    let data: unknown;
    try {
      data = text ? JSON.parse(text) : {};
    } catch {
      data = {};
    }
    if (!response.ok) {
      const error = data as MonoErrorBody;
      throw new MonobankApiError(response.status, error.errCode, error.errText);
    }
    return data as T;
  }
}
