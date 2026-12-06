/** Request body of POST /api/merchant/invoice/create (only the fields we use). */
export interface MonoCreateInvoiceRequest {
  /** In kopecks. */
  amount: number;
  ccy: number;
  merchantPaymInfo: { reference: string; destination: string };
  redirectUrl: string;
  webHookUrl?: string;
  /** Seconds. */
  validity: number;
}

export interface MonoCreateInvoiceResponse {
  invoiceId: string;
  pageUrl: string;
}

export type MonoInvoiceStatus =
  | 'created'
  | 'processing'
  | 'hold'
  | 'success'
  | 'failure'
  | 'reversed'
  | 'expired';

/** Body of a webhook and of GET /api/merchant/invoice/status. */
export interface MonoInvoiceState {
  invoiceId: string;
  status: MonoInvoiceStatus;
  /** In kopecks. */
  amount: number;
  ccy: number;
  reference?: string;
  failureReason?: string;
  errCode?: string;
  /** ISO 8601. */
  modifiedDate?: string;
}

export interface MonoErrorBody {
  errCode?: string;
  errText?: string;
}
