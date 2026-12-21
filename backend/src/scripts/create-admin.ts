import { NestFactory } from '@nestjs/core';
import { TypeOrmModule } from '@nestjs/typeorm';
import * as bcrypt from 'bcryptjs';
import { isEmail, isStrongPassword } from 'class-validator';
import { DataSource, Repository } from 'typeorm';
import { PASSWORD_REGEX } from '../common/validation';
import { loadAppConfig } from '../config/app.config';
import { buildDataSourceOptions } from '../config/database.config';
import { User } from '../modules/users/entities/user.entity';
import { Role } from '../modules/users/enums/role.enum';
import { normalizeEmail } from '../modules/users/users.service';

class SeedError extends Error {}

function readCredentials() {
  const email = normalizeEmail(process.env.ADMIN_EMAIL ?? '');
  const password = process.env.ADMIN_PASSWORD;
  if (email.length > 254 || !isEmail(email)) {
    throw new SeedError('ADMIN_EMAIL must be a valid email address.');
  }
  if (!password) throw new SeedError('ADMIN_PASSWORD is required.');

  // Login checks JS string length and bcrypt only uses the first 72 UTF-8 bytes.
  if (
    password.length > 64 ||
    !PASSWORD_REGEX.test(password) ||
    !isStrongPassword(password.trim(), { minLength: 16 }) ||
    bcrypt.truncates(password) ||
    normalizeEmail(password) === email
  ) {
    throw new SeedError(
      'ADMIN_PASSWORD must differ from the email and contain 16–64 characters ' +
        'with uppercase and lowercase letters, a digit and a symbol (max 72 UTF-8 bytes).',
    );
  }
  return { email, password };
}

async function seedAdmin(
  users: Repository<User>,
  { email, password }: ReturnType<typeof readCredentials>,
  rounds: number,
): Promise<string> {
  const findUser = () =>
    users.findOne({ where: { email }, select: { role: true } });
  let existing = await findUser();
  if (!existing) {
    const hash = await bcrypt.hash(password, rounds);
    try {
      await users.insert({
        firstName: 'HelpRadar',
        lastName: 'Administrator',
        email,
        password: hash,
        role: Role.Administrator,
        isConfirmedEmail: true,
      });
      return 'Administrator created. Complete two-factor setup on first login.';
    } catch (error) {
      // Another seed or a registration may have won the unique email constraint.
      if ((error as { code?: string })?.code !== '23505') throw error;
      existing = await findUser();
      if (!existing) throw error;
    }
  }
  if (existing.role !== Role.Administrator) {
    throw new SeedError(
      'Email belongs to a non-admin account. No changes made.',
    );
  }
  return 'Administrator already exists. No changes made.';
}

async function run(): Promise<string> {
  const credentials = readCredentials();
  const config = loadAppConfig();
  // Only open the database. Do not start the web app, scheduled jobs or migrations.
  const app = await NestFactory.createApplicationContext(
    TypeOrmModule.forRoot({
      ...buildDataSourceOptions(config),
      migrationsRun: false,
      logging: false,
      retryAttempts: 1,
      extra: { connectionTimeoutMillis: 10000, statement_timeout: 15000 },
    }),
    { logger: false, abortOnError: false },
  );
  try {
    const users = app.get(DataSource).getRepository(User);
    return await seedAdmin(users, credentials, config.bcryptRounds);
  } finally {
    await app.close();
  }
}

void run().then(
  (message) => {
    console.log('[SEED]', message);
    process.exit(0);
  },
  (error: unknown) => {
    // Driver errors can contain connection details, SQL and password hashes.
    const message =
      error instanceof SeedError
        ? error.message
        : 'Check the application configuration, database connection and migrations.';
    console.error('[SEED] Failed.', message);
    process.exit(1);
  },
);
