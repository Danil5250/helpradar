import { registerAs } from '@nestjs/config';
import './env';

export type MailDriver = 'log' | 'smtp' | 'gmail' | 'memory';

export interface AppConfig {
  nodeEnv: string;
  isProduction: boolean;
  isTest: boolean;
  port: number;
  appUrl: string;
  corsOrigins: string[];
  swagger: { username: string; password: string } | null;
  trustProxy: boolean | number | string;
  bcryptRounds: number;
  rateLimit: { accountPerMinute: number; authIpPerMinute: number };
  db: {
    host: string;
    port: number;
    username: string;
    password: string | undefined;
    database: string;
    ssl: boolean;
    sslRejectUnauthorized: boolean;
    migrationsRun: boolean;
    allowRemote: boolean;
  };
  mail: {
    driver: MailDriver;
    from: string;
    service: string | undefined;
    host: string | undefined;
    port: number;
    secure: boolean;
    user: string | undefined;
    password: string | undefined;
  };
  storage: { dir: string; urlSecret: string };
  aws: {
    region: string;
    bucket: string;
    accessKeyId: string;
    secretAccessKey: string;
  };
  /** Stream Chat; without a key the chat answers CHAT_UNAVAILABLE. `baseUrl` is only for another Stream region. */
  stream: { apiKey: string; apiSecret: string; baseUrl: string };
  stripe: {
    secretKey: string;
    webhookSecret: string;
    accounts: Record<string, string>;
  };
  geocoder: { baseUrl: string; userAgent: string; countryCodes: string };
  /** Extra stop words (comma separated STOP_WORDS) on top of the built-in list. */
  extraStopWords: string[];
}

const DEV_FILE_URL_SECRET = 'dev-only-insecure-secret-change-me';

function stripeAccounts(value: string | undefined): Record<string, string> {
  if (!value?.trim()) return {};
  const accounts: unknown = JSON.parse(value);
  if (
    !accounts ||
    typeof accounts !== 'object' ||
    Array.isArray(accounts) ||
    !Object.entries(accounts).every(
      ([id, account]) =>
        /^[1-9]\d*$/.test(id) &&
        typeof account === 'string' &&
        /^acct_[a-zA-Z0-9]+$/.test(account),
    )
  )
    throw new Error(
      'STRIPE_CONNECTED_ACCOUNTS must map HelpRadar user IDs to Stripe account IDs.',
    );
  return accounts as Record<string, string>;
}

const bool = (value: string | undefined, fallback: boolean): boolean => {
  if (value === undefined || value.trim() === '') return fallback;
  return ['1', 'true', 'yes', 'on'].includes(value.trim().toLowerCase());
};

const int = (value: string | undefined, fallback: number): number => {
  const parsed = Number.parseInt(value ?? '', 10);
  return Number.isFinite(parsed) ? parsed : fallback;
};

const list = (value: string | undefined, fallback: string[]): string[] => {
  const items = (value ?? '')
    .split(',')
    .map((item) => item.trim())
    .filter(Boolean);
  return items.length > 0 ? items : fallback;
};

const trustProxy = (value: string | undefined): boolean | number | string => {
  if (value === undefined || value.trim() === '') return false;
  const normalized = value.trim().toLowerCase();
  if (['true', 'yes', 'on'].includes(normalized)) return true;
  if (['false', 'no', 'off', '0'].includes(normalized)) return false;
  const hops = Number.parseInt(normalized, 10);
  return Number.isFinite(hops) ? hops : value.trim();
};

export function isLocalHost(host: string): boolean {
  return ['localhost', '127.0.0.1', '::1', '[::1]', 'postgres', 'db'].includes(
    host.trim().toLowerCase(),
  );
}

export function loadAppConfig(env: NodeJS.ProcessEnv = process.env): AppConfig {
  const nodeEnv = env.NODE_ENV ?? 'development';
  const isProduction = nodeEnv === 'production';
  const appUrl = (env.APP_URL ?? 'http://localhost:5173').replace(/\/+$/, '');
  const swaggerUsername = env.SWAGGER_USERNAME?.trim();
  const swaggerPassword = env.SWAGGER_PASSWORD;
  const swagger =
    swaggerUsername && !swaggerUsername.includes(':') && swaggerPassword?.trim()
      ? { username: swaggerUsername, password: swaggerPassword }
      : null;

  const fileUrlSecret = env.FILE_URL_SECRET?.trim();
  if (isProduction && (!fileUrlSecret || fileUrlSecret.length < 16)) {
    throw new Error(
      'FILE_URL_SECRET (at least 16 characters) is required in production.',
    );
  }

  const mailDriver = (env.MAIL_DRIVER ?? 'log').trim().toLowerCase();
  if (!['log', 'smtp', 'gmail', 'memory'].includes(mailDriver)) {
    throw new Error(
      `MAIL_DRIVER must be one of: log, smtp, gmail, memory (got "${mailDriver}").`,
    );
  }

  const mailUser =
    mailDriver === 'gmail'
      ? env.EMAIL_USER?.trim() || undefined
      : env.SMTP_USER || env.EMAIL_USER || undefined;

  return {
    nodeEnv,
    isProduction,
    isTest: nodeEnv === 'test',
    port: int(env.PORT, 8080),
    appUrl,
    corsOrigins: list(env.CORS_ORIGINS, [appUrl]),
    swagger,
    trustProxy: trustProxy(env.TRUST_PROXY),
    bcryptRounds: int(env.BCRYPT_ROUNDS, 12),
    rateLimit: {
      accountPerMinute: int(env.RATE_LIMIT_PER_MINUTE, 100),
      authIpPerMinute: int(env.AUTH_RATE_LIMIT_PER_MINUTE, 10),
    },
    db: {
      host: env.DB_HOST ?? 'localhost',
      port: int(env.DB_PORT, 5432),
      username: env.DB_USERNAME || env.USER || 'postgres',
      password: env.DB_PASSWORD ? env.DB_PASSWORD : undefined,
      database: env.DB_NAME ?? 'helpradar',
      ssl: bool(env.DB_SSL, false),
      sslRejectUnauthorized: bool(env.DB_SSL_REJECT_UNAUTHORIZED, true),
      migrationsRun: bool(env.DB_MIGRATIONS_RUN, true),
      allowRemote: bool(env.ALLOW_REMOTE_DB, false),
    },
    mail: {
      driver: mailDriver as MailDriver,
      from:
        env.MAIL_FROM?.trim() ||
        `HelpRadar Team <${mailUser && mailUser.includes('@') ? mailUser : 'no-reply@localhost'}>`,
      service: env.EMAIL_SERVICE || undefined,
      host: env.SMTP_HOST || undefined,
      port: int(env.SMTP_PORT, 587),
      secure: bool(env.SMTP_SECURE, false),
      user: mailUser,
      password:
        mailDriver === 'gmail'
          ? env.EMAIL_PASSWORD?.replace(/\s/g, '') || undefined
          : env.SMTP_PASSWORD || env.EMAIL_PASSWORD || undefined,
    },
    storage: {
      dir: env.STORAGE_DIR?.trim() || './storage',
      urlSecret: fileUrlSecret || DEV_FILE_URL_SECRET,
    },
    aws: {
      region: env.AWS_REGION?.trim() || 'eu-north-1',
      bucket: env.AWS_S3_BUCKET?.trim() || '',
      accessKeyId: env.AWS_ACCESS_KEY_ID?.trim() || '',
      secretAccessKey: env.AWS_SECRET_ACCESS_KEY?.trim() || '',
    },
    stream: {
      apiKey: env.STREAM_API_KEY?.trim() || '',
      apiSecret: env.STREAM_API_SECRET?.trim() || '',
      baseUrl: env.STREAM_BASE_URL?.trim() || '',
    },
    stripe: {
      secretKey: env.STRIPE_SECRET_KEY?.trim() || '',
      webhookSecret: env.STRIPE_WEBHOOK_SECRET?.trim() || '',
      accounts: stripeAccounts(env.STRIPE_CONNECTED_ACCOUNTS),
    },
    geocoder: {
      baseUrl: (
        env.GEOCODER_BASE_URL ?? 'https://nominatim.openstreetmap.org'
      ).replace(/\/+$/, ''),
      userAgent: env.GEOCODER_USER_AGENT?.trim() || 'HelpRadar/1.1',
      countryCodes: env.GEOCODER_COUNTRY_CODES?.trim() || 'ua',
    },
    extraStopWords: list(env.STOP_WORDS, []),
  };
}

export default registerAs('app', () => loadAppConfig());
