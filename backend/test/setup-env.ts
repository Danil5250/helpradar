import '../src/config/env';

// The E2E database is provisioned from DB_* by pretest:e2e, never from a deployment URL.
Object.assign(process.env, {
  NODE_ENV: 'test',
  DATABASE_URL: '',
  ALLOW_REMOTE_DB: 'false',
  DB_MIGRATIONS_RUN: 'true',
  DISABLE_SCHEDULER: 'true',
  MAIL_DRIVER: 'memory',
  BCRYPT_ROUNDS: '4',
});
