import './setup-env';
import { DataSource } from 'typeorm';
import { isLocalHost, loadAppConfig } from '../src/config/app.config';

/** Starts every test run with an empty schema, so the migrations are verified on a fresh database too. */
export default async function globalSetup(): Promise<void> {
  // Set the suffix once, before Jest starts the test suites.
  const { db } = loadAppConfig();
  if (!isLocalHost(db.host)) throw new Error('E2E requires local PostgreSQL.');
  const database = `${db.database}_test`;
  if (!/^[A-Za-z0-9_]{1,63}$/.test(database)) {
    throw new Error('Invalid E2E database name.');
  }
  process.env.DB_NAME = database;
  const client = new DataSource({
    type: 'postgres',
    host: db.host,
    port: db.port,
    username: db.username,
    password: db.password,
    database,
    ssl: db.ssl ? { rejectUnauthorized: db.sslRejectUnauthorized } : false,
  });
  await client.initialize();
  try {
    await client.query('DROP SCHEMA public CASCADE; CREATE SCHEMA public;');
  } finally {
    await client.destroy();
  }
}
