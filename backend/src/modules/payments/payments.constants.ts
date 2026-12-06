/** Full path (with the global prefix) of the monobank webhook; app.setup keeps its body raw. */
export const MONOBANK_WEBHOOK_PATH = '/api/payments/mono-webhook';

/** Donation limits in whole hryvnias. */
export const MIN_DONATION = 1;
export const MAX_DONATION = 999_999;

/** monobank ISO 4217 code of the hryvnia. */
export const UAH_CODE = 980;

/** How long an unpaid invoice stays valid, in seconds. */
export const INVOICE_VALIDITY_SECONDS = 3600;

/** A rejected signature may only trigger one public key download per this interval (ms). */
export const PUBKEY_REFRESH_INTERVAL_MS = 60_000;
