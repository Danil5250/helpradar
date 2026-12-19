import { NestExpressApplication } from '@nestjs/platform-express';
import { Test } from '@nestjs/testing';
import { hash } from 'bcryptjs';
import request from 'supertest';
import { DataSource } from 'typeorm';
import { AppModule } from '../src/app.module';
import { configureApp } from '../src/app.setup';
import appConfig, { loadAppConfig } from '../src/config/app.config';
import { UserSession } from '../src/modules/auth/entities/user-session.entity';
import { User } from '../src/modules/users/entities/user.entity';

it('keeps sessions on the Nuxt origin behind one trusted proxy', async () => {
  const origin = 'https://web.example.test';
  const config = loadAppConfig({
    NODE_ENV: 'production',
    APP_URL: origin,
    FILE_URL_SECRET: 'a-secure-test-secret',
    BCRYPT_ROUNDS: '4',
    MAIL_DRIVER: 'memory',
  });
  // Exercise production HTTP settings against the isolated local test database.
  const { db } = loadAppConfig();
  const moduleRef = await Test.createTestingModule({ imports: [AppModule] })
    .overrideProvider(appConfig.KEY)
    .useValue({ ...config, db })
    .compile();
  const app = moduleRef.createNestApplication<NestExpressApplication>();
  try {
    configureApp(app, config);
    await app.init();
    const api = request(app.getHttpServer());
    const dataSource = app.get(DataSource);
    const credentials = { email: 'proxy@example.test', password: 'Test1234' };
    const user = await dataSource.manager.save(User, {
      firstName: 'Proxy',
      lastName: 'Test',
      email: credentials.email,
      password: await hash(credentials.password, 4),
      isConfirmedEmail: true,
    });
    const login = await api
      .post('/api/auth/login')
      .set('Origin', origin)
      .set('X-Forwarded-Proto', 'https')
      .set('X-Forwarded-For', '192.0.2.1, 192.0.2.2')
      .send(credentials)
      .expect(200)
      .expect('Access-Control-Allow-Origin', origin)
      .expect('Access-Control-Allow-Credentials', 'true');
    const cookie = login.headers['set-cookie'][0];
    expect(cookie).toContain('HttpOnly');
    expect(cookie).toContain('Secure');
    expect(cookie).toContain('SameSite=Lax');
    expect(cookie).not.toContain('Domain=');
    const session = await dataSource.manager.findOneByOrFail(UserSession, {
      userId: user.id,
    });
    expect(session.ip).toBe('192.0.2.2');
    await api
      .post('/api/auth/logout')
      .set('Cookie', cookie.split(';')[0])
      .set('Origin', 'https://other.example.test')
      .expect(403);
    await api
      .post('/api/auth/logout')
      .set('Cookie', cookie.split(';')[0])
      .set('Origin', origin)
      .expect(200);
  } finally {
    await app.close();
  }
});
