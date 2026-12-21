const { describe, it, before, after } = require('node:test');
const assert = require('node:assert/strict');
const { execFile } = require('node:child_process');
const { promisify } = require('node:util');
const { randomBytes } = require('node:crypto');
const { mkdtemp, rm } = require('node:fs/promises');
const { tmpdir } = require('node:os');
const { join } = require('node:path');
const { Client } = require('pg');
const bcrypt = require('bcryptjs');
const {
  generateKeyPairSync,
  sign: signBody,
  verify: verifySignature,
} = require('node:crypto');
const { Test } = require('@nestjs/testing');
const { MonobankClient } = require('../dist/modules/payments/monobank.client');
const { DataSource } = require('typeorm');
const { loadAppConfig, isLocalHost } = require('../dist/config/app.config');
const { configureApp } = require('../dist/app.setup');
const {
  AlignHelpResponseStatuses1794100004000,
} = require('../dist/migrations/1794100004000-AlignHelpResponseStatuses');
const {
  AddProfileActivityHistory1796700000000,
} = require('../dist/migrations/1796700000000-AddProfileActivityHistory');
const {
  FileStorage,
  LocalFileStorage,
} = require('../dist/modules/storage/file-storage');
const {
  GeocodingProvider,
} = require('../dist/modules/geocoding/geocoding.provider');
const { User } = require('../dist/modules/users/entities/user.entity');
const {
  Volunteer,
} = require('../dist/modules/users/entities/volunteer.entity');
const {
  PersonInNeed,
} = require('../dist/modules/users/entities/person-in-need.entity');
const {
  Announcement,
} = require('../dist/modules/announcement/entities/announcement.entity');
const {
  AnnouncementService,
} = require('../dist/modules/announcement/announcement.service');

void describe('Help workflow with real HTTP, sessions, PostgreSQL and migrations', () => {
  // Never let a developer's connection URL override the temporary DB_NAME.
  process.env.DATABASE_URL = '';
  const config = loadAppConfig();
  const database = `helpradar_help_test_${randomBytes(6).toString('hex')}`;
  let app, admin, db, base, storageDir;
  const actors = {};
  // a stand-in for monobank: it signs webhooks with its own key pair and records the invoices
  const monoKeys = generateKeyPairSync('ec', { namedCurve: 'P-256' });
  const mono = {
    isConfigured: true,
    invoices: [],
    state: {},
    createInvoice: async (body) => {
      const invoiceId = `inv${mono.invoices.length + 1}`;
      mono.invoices.push({ invoiceId, body });
      return { invoiceId, pageUrl: `https://pay.monobank.test/${invoiceId}` };
    },
    getInvoiceStatus: async (invoiceId) => mono.state[invoiceId],
    verifySignature: async (rawBody, xSign) =>
      verifySignature(
        'sha256',
        rawBody,
        monoKeys.publicKey,
        Buffer.from(xSign, 'base64'),
      ),
  };

  async function api(actor, path, method = 'GET', body) {
    const response = await fetch(`${base}/api${path}`, {
      method,
      headers: {
        'Content-Type': 'application/json',
        Origin: config.appUrl,
        ...(actor ? { Cookie: actor.cookie } : {}),
      },
      ...(body === undefined ? {} : { body: JSON.stringify(body) }),
    });
    return { status: response.status, body: await response.json(), response };
  }

  async function announcement(actor, title = 'A request for help') {
    const result = await api(actor, '/announcements', 'POST', {
      title,
      description: 'A local integration test for the help workflow.',
      categoryId: 1,
      latitude: 50.4501,
      longitude: 30.5234,
    });
    assert.equal(result.status, 201, JSON.stringify(result.body));
    return result.body.announcement;
  }

  async function requestDirectHelp(offerId) {
    const result = await api(
      actors.requester,
      `/announcements/${offerId}/receive-help`,
      'POST',
    );
    assert.equal(result.status, 201, JSON.stringify(result.body));
    return result.body.id;
  }

  before(
    async () => {
      assert(
        isLocalHost(config.db.host),
        'These tests only run against local PostgreSQL.',
      );
      admin = new Client({
        host: config.db.host,
        port: config.db.port,
        user: config.db.username,
        password: config.db.password,
        database: 'postgres',
      });
      await admin.connect();
      await admin.query(`CREATE DATABASE "${database}"`);
      await admin.query(`ALTER DATABASE "${database}" SET timezone TO 'UTC'`);
      Object.assign(process.env, {
        NODE_ENV: 'test',
        DB_NAME: database,
        DB_MIGRATIONS_RUN: 'true',
        DISABLE_SCHEDULER: 'true',
        MAIL_DRIVER: 'memory',
        AUTH_RATE_LIMIT_PER_MINUTE: '10000',
        RATE_LIMIT_PER_MINUTE: '10000',
        MONOBANK_TOKEN: 'integration-token',
        MONOBANK_WEBHOOK_URL:
          'https://api.helpradar.test/api/payments/mono-webhook',
      });
      storageDir = await mkdtemp(join(tmpdir(), 'helpradar-integration-'));
      const { AppModule } = require('../dist/app.module');
      const moduleRef = await Test.createTestingModule({ imports: [AppModule] })
        .overrideProvider(MonobankClient)
        .useValue(mono)
        .overrideProvider(FileStorage)
        .useValue(new LocalFileStorage(storageDir))
        .overrideProvider(GeocodingProvider)
        .useValue({ search: async () => [], reverse: async () => null })
        .compile();
      app = moduleRef.createNestApplication({ logger: false });
      configureApp(app, loadAppConfig());
      await app.listen(0, '127.0.0.1');
      base = await app.getUrl();
      db = app.get(DataSource);
      for (const [key, role] of [
        ['requester', 'person_in_need'],
        ['stranger', 'person_in_need'],
        ['volunteer', 'volunteer'],
        ['otherVolunteer', 'volunteer'],
      ]) {
        const user = await db.manager.save(
          User,
          db.manager.create(User, {
            firstName: 'Test',
            lastName: key,
            email: `${key.toLowerCase()}@example.test`,
            role,
            isConfirmedEmail: true,
            password: await bcrypt.hash('HelpRadarTest123', 4),
            phoneNumber: '+380501234567',
          }),
        );
        await db.manager.save(role === 'volunteer' ? Volunteer : PersonInNeed, {
          userId: user.id,
          city: 'Київ',
        });
        const login = await api(null, '/auth/login', 'POST', {
          email: user.email,
          password: 'HelpRadarTest123',
        });
        assert.equal(login.status, 200, JSON.stringify(login.body));
        actors[key] = {
          id: user.id,
          cookie: login.response.headers.get('set-cookie').split(';')[0],
        };
      }
    },
    { timeout: 30000 },
  );

  after(async () => {
    try {
      if (app) await app.close();
    } finally {
      try {
        if (admin) {
          try {
            await admin.query(
              `DROP DATABASE IF EXISTS "${database}" WITH (FORCE)`,
            );
          } finally {
            await admin.end();
          }
        }
      } finally {
        if (storageDir) await rm(storageDir, { recursive: true, force: true });
      }
    }
  });

  void it('seeds one administrator and preserves credentials and other roles', async () => {
    const script = join(__dirname, '../dist/scripts/create-admin.js');
    const password = 'Test!9' + randomBytes(16).toString('hex');
    const seed = (email, secret = password) =>
      promisify(execFile)(process.execPath, [script], {
        env: {
          ...process.env,
          DATABASE_URL: '',
          DB_NAME: database,
          ADMIN_EMAIL: email,
          ADMIN_PASSWORD: secret,
        },
      });

    const email = 'initial-admin@example.test';
    await assert.rejects(seed(email, 'Weak123!'), {
      code: 1,
      stderr: /\[SEED\] Failed.*ADMIN_PASSWORD/,
    });
    const results = await Promise.all([
      seed(email),
      seed(' Initial-Admin@Example.TEST '),
    ]);
    const logs = results
      .map(({ stdout, stderr }) => stdout + stderr)
      .join('\n');
    assert.match(logs, /\[SEED\] Administrator created/);
    assert.match(logs, /\[SEED\] Administrator already exists/);
    assert.ok(!logs.includes(password));

    await seed(email, password + '2');
    const login = await api(null, '/auth/login', 'POST', { email, password });
    assert.equal(login.status, 200);
    assert.equal(login.body.user.role, 'administrator');
    const cookie = login.response.headers.get('set-cookie').split(';')[0];
    const status = await api({ cookie }, '/admin/2fa');
    assert.equal(status.status, 200);
    assert.equal(status.body.verified, false);

    const volunteer = { email: 'volunteer@example.test' };
    await assert.rejects(seed(volunteer.email), {
      code: 1,
      stderr: /\[SEED\] Failed.*non-admin/,
    });
    const unchanged = await db.manager.findOneByOrFail(User, volunteer);
    assert.equal(unchanged.role, 'volunteer');
  });

  void it('credits a gathering once after a signed monobank payment', async () => {
    const author = actors.volunteer;
    const { body, status } = await api(author, '/gatherings', 'POST', {
      title: 'Hospital equipment',
      description: 'Equipment for the hospital.',
      whoNeedsHelp: 'Local hospital',
      whereSpent: 'Equipment',
      categoryId: 1,
      goal: 1000,
      collected: 20,
      jarUrl: 'https://send.monobank.ua/jar/12345',
    });
    assert.equal(status, 201, JSON.stringify(body));
    assert.equal(body.gathering.cardPaymentsEnabled, true);
    assert.equal(body.gathering.cardCollected, 0);
    const path = `/gatherings/${body.gathering.id}`;
    const create = (payload) =>
      api(null, '/payments/create', 'POST', {
        gatheringId: body.gathering.id,
        amount: 100,
        ...payload,
      });

    for (const amount of [-1, 0, 50.5, 1000000, '100'])
      assert.equal((await create({ amount })).status, 400);
    assert.equal((await create({ extra: true })).status, 400);
    assert.equal((await create({ gatheringId: 999999 })).status, 404);
    const own = await api(author, '/payments/create', 'POST', {
      gatheringId: body.gathering.id,
      amount: 100,
    });
    assert.equal(own.status, 403, JSON.stringify(own.body));
    assert.equal(own.body.code, 'PAYMENT_OWN_GATHERING');

    const created = await create();
    assert.equal(created.status, 201, JSON.stringify(created.body));
    const { invoiceId, pageUrl } = created.body;
    assert.equal(pageUrl, `https://pay.monobank.test/${invoiceId}`);
    const [{ body: invoice }] = mono.invoices.filter(
      (item) => item.invoiceId === invoiceId,
    );
    assert.equal(invoice.amount, 10000);
    assert.equal(invoice.ccy, 980);
    assert.equal(invoice.validity, 3600);
    assert.equal(invoice.redirectUrl, `${config.appUrl}${path}?payment=mono`);
    assert.equal(
      invoice.webHookUrl,
      'https://api.helpradar.test/api/payments/mono-webhook',
    );
    const [donation] = await db.query(
      'SELECT * FROM gathering_donations WHERE invoice_id = $1',
      [invoiceId],
    );
    assert.equal(donation.status, 'created');
    assert.equal(donation.reference, invoice.merchantPaymInfo.reference);

    const state = (changes = {}) => ({
      invoiceId,
      status: 'success',
      amount: 10000,
      ccy: 980,
      reference: donation.reference,
      modifiedDate: '2026-12-02T12:00:05Z',
      ...changes,
    });
    async function deliver(changes = {}, signature) {
      // the signature covers these exact bytes, which are not what JSON.stringify gives by default
      const payload = JSON.stringify(state(changes), null, 2);
      return fetch(`${base}/api/payments/mono-webhook`, {
        method: 'POST',
        headers: {
          'Content-Type': 'application/json',
          'X-Sign':
            signature ??
            signBody(
              'sha256',
              Buffer.from(payload),
              monoKeys.privateKey,
            ).toString('base64'),
        },
        body: payload,
      });
    }
    const gathering = async () => (await api(null, path)).body.gathering;
    const statusOf = async () =>
      (await api(null, `/payments/${invoiceId}/status`)).body.status;

    // forged and unsigned webhooks change nothing
    assert.equal((await deliver({}, 'AAAA')).status, 401);
    const response = await fetch(`${base}/api/payments/mono-webhook`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(state()),
    });
    assert.equal(response.status, 401);
    for (const changes of [{ amount: 9000 }, { ccy: 840 }, { reference: 'x' }])
      assert.equal((await deliver(changes)).status, 200);
    assert.equal((await gathering()).cardCollected, 0);

    // monobank reports a payment that is still in progress
    mono.state[invoiceId] = state({
      status: 'processing',
      modifiedDate: '2026-12-02T12:00:01Z',
    });
    assert.equal(await statusOf(), 'processing');
    assert.equal((await api(null, '/payments/unknown/status')).status, 404);

    // three parallel deliveries of the same success credit the gathering once
    for (const res of await Promise.all([deliver(), deliver(), deliver()]))
      assert.equal(res.status, 200);
    assert.equal((await gathering()).cardCollected, 100);
    // a repeated or older event is acknowledged and ignored
    assert.equal((await deliver()).status, 200);
    assert.equal(
      (
        await deliver({
          status: 'processing',
          modifiedDate: '2026-12-02T11:00:00Z',
        })
      ).status,
      200,
    );
    mono.state[invoiceId] = state();
    assert.equal(await statusOf(), 'success');
    assert.equal((await gathering()).cardCollected, 100);

    // the author edits only the jar balance
    const edit = await api(author, path, 'PATCH', { collected: 40 });
    assert.equal(edit.body.gathering.collected, 40);
    assert.equal(edit.body.gathering.cardCollected, 100);
    assert.equal(
      (await api(author, path, 'PATCH', { cardCollected: 5 })).status,
      400,
    );

    // a refund takes the sum back, once
    for (let i = 0; i < 2; i++)
      assert.equal(
        (
          await deliver({
            status: 'reversed',
            modifiedDate: '2026-12-02T13:00:00Z',
          })
        ).status,
        200,
      );
    assert.equal((await gathering()).cardCollected, 0);

    assert.equal((await api(author, `${path}/close`, 'POST')).status, 200);
    assert.equal((await create()).status, 404);
    assert.equal(mono.invoices.length, 1);
  });

  void it('requires a session and the correct role', async () => {
    assert.equal((await api(null, '/help')).status, 401);
    const request = await announcement(actors.requester);
    assert.equal(
      (
        await api(
          actors.stranger,
          `/announcements/${request.id}/respond`,
          'POST',
        )
      ).status,
      403,
    );
  });

  void it('connects a volunteer response, recipient confirmation, completion, creation and editing of a review', async () => {
    const request = await announcement(actors.requester);
    const sent = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    assert.equal(sent.status, 201, JSON.stringify(sent.body));
    assert.deepEqual(sent.body.actions, ['withdraw']);
    assert.equal(sent.body.contactPhone, null);
    assert.equal(
      (
        await api(
          actors.volunteer,
          `/announcements/${request.id}/respond`,
          'POST',
        )
      ).status,
      409,
    );
    const id = sent.body.id;
    assert.equal(
      (await api(actors.volunteer, `/help/${id}/accept`, 'POST')).status,
      409,
    );
    // Default privacy hides phone even during InProgress until owner opts in (SRS 3.2.12.3, 3.2.15)
    await api(actors.volunteer, '/profile', 'PATCH', {
      showPhoneToConfirmedPartner: false,
    });
    const acceptedHidden = await api(
      actors.requester,
      `/help/${id}/accept`,
      'POST',
    );
    assert.equal(
      acceptedHidden.status,
      200,
      JSON.stringify(acceptedHidden.body),
    );
    assert.equal(acceptedHidden.body.request.status, 'InProgress');
    assert.equal(acceptedHidden.body.contactPhone, null);
    assert.equal(acceptedHidden.body.contactPhoneHidden, true);
    assert.equal(acceptedHidden.body.canReview, false);

    // Public profile while opted out: hidden from active partner too
    const vHidden = await api(
      actors.requester,
      `/users/${actors.volunteer.id}`,
    );
    assert.equal(vHidden.body.phoneNumber, null);
    assert.equal(vHidden.body.phoneHidden, true);

    // Opt in: active InProgress partner sees phone on both Help and Public Profile; guest/stranger do not
    await api(actors.volunteer, '/profile', 'PATCH', {
      showPhoneToConfirmedPartner: true,
    });
    const vPartner = await api(
      actors.requester,
      `/users/${actors.volunteer.id}`,
    );
    assert.equal(vPartner.body.phoneNumber, '+380501234567');
    assert.equal(vPartner.body.phoneHidden, false);
    const vGuest = await api(null, `/users/${actors.volunteer.id}`);
    assert.equal(vGuest.body.phoneNumber, null);
    assert.equal(vGuest.body.phoneHidden, true);
    const vStranger = await api(
      actors.stranger,
      `/users/${actors.volunteer.id}`,
    );
    assert.equal(vStranger.body.phoneNumber, null);
    assert.equal(vStranger.body.phoneHidden, true);
    const mineActive = await api(actors.requester, '/help');
    const activeConn = mineActive.body.items.find((item) => item.id === id);
    assert.equal(activeConn.contactPhone, '+380501234567');
    assert.equal(activeConn.contactPhoneHidden, false);

    assert.equal(
      (await api(actors.volunteer, `/help/${id}/complete`, 'POST')).status,
      409,
    );
    const completed = await api(
      actors.requester,
      `/help/${id}/complete`,
      'POST',
    );
    assert.equal(completed.status, 200, JSON.stringify(completed.body));
    assert.equal(completed.body.request.status, 'Completed');
    assert.equal(completed.body.contactPhone, null);
    assert.equal(completed.body.contactPhoneHidden, false);
    assert.equal(completed.body.canReview, true);

    // Revoked on public profile right after completion
    const vAfterComplete = await api(
      actors.requester,
      `/users/${actors.volunteer.id}`,
    );
    assert.equal(vAfterComplete.body.phoneNumber, null);
    assert.equal(vAfterComplete.body.phoneHidden, true);
    const review = await api(
      actors.requester,
      `/announcements/${request.id}/comments`,
      'POST',
      { rating: 5, description: 'Thank you for the help!' },
    );
    assert.equal(review.status, 201, JSON.stringify(review.body));
    assert.equal(
      (
        await api(
          actors.stranger,
          `/comments/${review.body.comment.id}`,
          'PATCH',
          { rating: 1 },
        )
      ).status,
      404,
    );
    const edited = await api(
      actors.requester,
      `/comments/${review.body.comment.id}`,
      'PATCH',
      { rating: 4, description: '' },
    );
    assert.equal(edited.status, 200, JSON.stringify(edited.body));
    assert.equal(edited.body.comment.description, '');
    const profile = await api(null, `/users/${actors.volunteer.id}`);
    assert.equal(profile.body.rating, 4);
    assert.equal(profile.body.reviewsCount, 1);
  });

  void it('lets a recipient request help from an offer, with acceptance only by that volunteer', async () => {
    const request = await announcement(actors.requester);
    const offer = await announcement(actors.volunteer, 'An offer to help');
    const invited = await api(
      actors.requester,
      `/announcements/${offer.id}/request-help`,
      'POST',
      { requestId: request.id },
    );
    assert.equal(invited.status, 201, JSON.stringify(invited.body));
    assert.equal(invited.body.initiatedBy, 'requester');
    assert.equal(
      (await api(actors.requester, `/help/${invited.body.id}/accept`, 'POST'))
        .status,
      409,
    );
    const inbox = await api(actors.volunteer, '/help');
    assert(
      inbox.body.items.some(
        (item) =>
          item.id === invited.body.id && item.actions.includes('accept'),
      ),
    );
    const accepted = await api(
      actors.volunteer,
      `/help/${invited.body.id}/accept`,
      'POST',
    );
    assert.equal(accepted.body.request.status, 'InProgress');
    assert.equal(
      (await api(actors.stranger, `/help/${invited.body.id}/complete`, 'POST'))
        .status,
      404,
    );
  });

  void it('blocks deletion of ongoing direct help and lets the recipient finish after the offer is closed', async () => {
    const offer = await announcement(actors.volunteer, 'Direct help offer');
    const path = `/announcements/${offer.id}`;
    const id = await requestDirectHelp(offer.id);
    const pending = await api(actors.volunteer, path);
    assert.equal(pending.body.announcement.deleteBlockedByOngoingHelp, false);
    assert(pending.body.announcement.allowedActions.includes('delete'));

    const accepted = await api(actors.volunteer, `/help/${id}/accept`, 'POST');
    assert.equal(accepted.status, 200, JSON.stringify(accepted.body));
    const blocked = await api(actors.volunteer, path, 'DELETE');
    assert.equal(blocked.status, 409);
    assert.equal(blocked.body.code, 'DELETE_IN_PROGRESS');

    const details = (await api(actors.volunteer, path)).body.announcement;
    const owned = (
      await api(actors.volunteer, '/announcements/mine')
    ).body.items.find((item) => item.id === offer.id);
    for (const item of [details, owned]) {
      assert.equal(item.deleteBlockedByOngoingHelp, true);
      assert(!item.allowedActions.includes('delete'));
      assert(item.allowedActions.includes('close'));
    }
    assert.equal(
      (await api(null, path)).body.announcement.deleteBlockedByOngoingHelp,
      false,
    );

    const closed = await api(actors.volunteer, `${path}/close`, 'POST');
    assert.equal(closed.status, 200, JSON.stringify(closed.body));
    assert.equal(closed.body.announcement.status, 'Resolved');
    assert.equal(
      (await api(actors.volunteer, path, 'DELETE')).body.code,
      'DELETE_IN_PROGRESS',
    );

    const completed = await api(
      actors.requester,
      `/help/${id}/complete`,
      'POST',
    );
    assert.equal(completed.status, 200, JSON.stringify(completed.body));
    assert.equal(completed.body.request.status, 'Completed');
    assert.equal(completed.body.canReview, true);
    const readyToDelete = (await api(actors.volunteer, path)).body.announcement;
    assert.equal(readyToDelete.deleteBlockedByOngoingHelp, false);
    assert(readyToDelete.allowedActions.includes('delete'));
    assert.equal((await api(actors.volunteer, path, 'DELETE')).status, 200);
    assert.equal((await api(null, path)).status, 404);
  });

  void it('serializes accepting a direct response with deleting its offer', async () => {
    const offer = await announcement(
      actors.volunteer,
      'Concurrent direct offer',
    );
    const path = `/announcements/${offer.id}`;
    const id = await requestDirectHelp(offer.id);
    const [accepted, deleted] = await Promise.all([
      api(actors.volunteer, `/help/${id}/accept`, 'POST'),
      api(actors.volunteer, path, 'DELETE'),
    ]);
    assert.deepEqual(
      [accepted.status, deleted.status].sort((a, b) => a - b),
      [200, 409],
    );
    if (accepted.status === 200) {
      assert.equal(deleted.body.code, 'DELETE_IN_PROGRESS');
      assert.equal(
        (await api(actors.volunteer, `/help/${id}/cancel`, 'POST')).status,
        200,
      );
      assert.equal((await api(actors.volunteer, path, 'DELETE')).status, 200);
    }
    assert.equal((await api(null, path)).status, 404);
  });

  void it('skips stale offers with ongoing direct help during scheduled deletion', async () => {
    const offer = await announcement(actors.volunteer, 'Stale direct offer');
    const id = await requestDirectHelp(offer.id);
    assert.equal(
      (await api(actors.volunteer, `/help/${id}/accept`, 'POST')).status,
      200,
    );
    await db.manager.update(Announcement, offer.id, {
      status: 'Closed',
      closedAt: new Date(Date.now() - 31 * 86_400_000),
    });

    const announcements = app.get(AnnouncementService);
    await announcements.deleteStaleClosed();
    const path = `/announcements/${offer.id}`;
    assert.equal(
      (await api(actors.volunteer, path)).body.announcement.status,
      'Closed',
    );
    assert.equal(
      (await api(actors.volunteer, `/help/${id}/cancel`, 'POST')).status,
      200,
    );
    await announcements.deleteStaleClosed();
    assert.equal((await api(null, path)).status, 404);
  });

  void it('lets both participants recover ongoing help on an already deleted offer', async () => {
    const offer = await announcement(
      actors.volunteer,
      'Already deleted direct offer',
    );
    const id = await requestDirectHelp(offer.id);
    assert.equal(
      (await api(actors.volunteer, `/help/${id}/accept`, 'POST')).status,
      200,
    );
    await db.manager.update(Announcement, offer.id, { status: 'Deleted' });

    for (const [actor, actions] of [
      [actors.requester, ['complete', 'cancel']],
      [actors.volunteer, ['cancel']],
    ]) {
      const inbox = await api(actor, '/help');
      const connection = inbox.body.items.find((item) => item.id === id);
      assert.equal(connection.request.status, 'InProgress');
      assert.equal(connection.request.announcementDeleted, true);
      assert.deepEqual(connection.actions, actions);
    }
    assert(
      !(await api(actors.stranger, '/help')).body.items.some(
        (item) => item.id === id,
      ),
    );
    assert.equal(
      (await api(actors.stranger, `/help/${id}/cancel`, 'POST')).status,
      404,
    );
    assert.equal((await api(null, `/announcements/${offer.id}`)).status, 404);
    assert.equal(
      (
        await api(
          actors.stranger,
          `/announcements/${offer.id}/receive-help`,
          'POST',
        )
      ).status,
      409,
    );
    const completed = await api(
      actors.requester,
      `/help/${id}/complete`,
      'POST',
    );
    assert.equal(completed.status, 200, JSON.stringify(completed.body));
    assert.equal(completed.body.request.status, 'Completed');
    assert(
      (await api(actors.volunteer, '/help')).body.items.some(
        (item) => item.id === id,
      ),
    );
  });

  void it('does not expose responses or contact details to unrelated users', async () => {
    const request = await announcement(actors.requester);
    const sent = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    const overview = await api(
      actors.stranger,
      `/announcements/${request.id}/help`,
    );
    assert.deepEqual(overview.body.connections, []);
    assert.equal(
      (await api(actors.stranger, `/help/${sent.body.id}/accept`, 'POST'))
        .status,
      404,
    );
    const offer = await announcement(actors.volunteer, 'Another offer to help');
    assert.equal(
      (
        await api(
          actors.stranger,
          `/announcements/${offer.id}/request-help`,
          'POST',
          { requestId: request.id },
        )
      ).status,
      403,
    );
    assert.equal(
      (
        await api(
          actors.requester,
          `/announcements/${offer.id}/request-help`,
          'POST',
          {},
        )
      ).status,
      400,
    );
  });

  void it('selects exactly one volunteer when two accept requests race', async () => {
    const request = await announcement(actors.requester);
    const a = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    const b = await api(
      actors.otherVolunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    const results = await Promise.all(
      [a, b].map((row) =>
        api(actors.requester, `/help/${row.body.id}/accept`, 'POST'),
      ),
    );
    assert.deepEqual(
      results.map((result) => result.status).sort((a, b) => a - b),
      [200, 409],
    );
    const overview = await api(
      actors.requester,
      `/announcements/${request.id}/help`,
    );
    assert.equal(
      overview.body.connections.filter((row) => row.status === 'Accepted')
        .length,
      1,
    );
    assert.equal(
      overview.body.connections.filter((row) => row.status === 'Rejected')
        .length,
      1,
    );
  });

  void it('supports withdrawal, decline and cancellation without allowing a false review', async () => {
    const request = await announcement(actors.requester);
    let sent = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    assert.equal(
      (await api(actors.volunteer, `/help/${sent.body.id}/withdraw`, 'POST'))
        .body.status,
      'Rejected',
    );
    sent = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    assert.equal(
      (await api(actors.requester, `/help/${sent.body.id}/decline`, 'POST'))
        .body.status,
      'Rejected',
    );
    sent = await api(
      actors.volunteer,
      `/announcements/${request.id}/respond`,
      'POST',
    );
    await api(actors.requester, `/help/${sent.body.id}/accept`, 'POST');
    const cancelled = await api(
      actors.volunteer,
      `/help/${sent.body.id}/cancel`,
      'POST',
    );
    assert.equal(cancelled.body.request.status, 'Active');
    assert.equal(cancelled.body.contactPhone, null);
    assert.equal(cancelled.body.canReview, false);
    assert.equal(
      (
        await api(
          actors.requester,
          `/announcements/${request.id}/comments`,
          'POST',
          { rating: 5 },
        )
      ).status,
      403,
    );
  });

  void it('rejects responses on expired requests', async () => {
    const request = await announcement(actors.requester);
    await db.manager.update(Announcement, request.id, {
      datePosted: new Date(Date.now() - 86400000),
      expiresAt: new Date(Date.now() - 1000),
    });
    assert.equal(
      (
        await api(
          actors.volunteer,
          `/announcements/${request.id}/respond`,
          'POST',
        )
      ).status,
      409,
    );
  });

  void it('migrates legacy rejection states while preserving response rows', async () => {
    const rows = await db.query(
      `SELECT id FROM help_responses WHERE status = 'Rejected' ORDER BY id LIMIT 2`,
    );
    assert.equal(rows.length, 2);
    const runner = db.createQueryRunner();
    await runner.connect();
    try {
      await runner.startTransaction();
      const migration = new AlignHelpResponseStatuses1794100004000();
      await migration.down(runner);
      await runner.query(
        `UPDATE help_responses SET status = 'Withdrawn' WHERE id = $1`,
        [rows[0].id],
      );
      await migration.up(runner);
      const upgraded = await runner.query(
        `SELECT id, status FROM help_responses WHERE id = ANY($1::int[]) ORDER BY id`,
        [rows.map((row) => row.id)],
      );
      assert.deepEqual(
        upgraded,
        rows.map((row) => ({ id: row.id, status: 'Rejected' })),
      );
    } finally {
      try {
        if (runner.isTransactionActive) await runner.rollbackTransaction();
      } finally {
        await runner.release();
      }
    }
  });

  void it('edits and resolves an owned request, removes its map marker, and keeps its shared link readable', async () => {
    const request = await announcement(
      actors.stranger,
      'Sprint acceptance request',
    );
    const path = `/announcements/${request.id}`;
    assert.equal(
      (await api(actors.volunteer, path, 'PATCH', { title: 'Foreign change' }))
        .status,
      403,
    );
    assert.equal(
      (await api(actors.stranger, path, 'PATCH', { title: '' })).status,
      400,
    );
    const edited = await api(actors.stranger, path, 'PATCH', {
      title: 'Updated request title',
      description: 'Updated details for the map popup and public link.',
    });
    assert.equal(edited.status, 200, JSON.stringify(edited.body));
    assert.equal(
      (await api(null, path)).body.announcement.title,
      'Updated request title',
    );
    const query =
      '/announcements/map?lat=50.45&lng=30.52&radius=1&north=50.46&south=50.44&east=30.54&west=30.50';
    const visible = await api(actors.stranger, query);
    assert.equal(visible.status, 200, JSON.stringify(visible.body));
    const marker = visible.body.items.find((item) => item.id === request.id);
    assert(marker, 'The author must also see their request on the map.');
    assert.deepEqual(marker.approxLocation, request.approxLocation);
    assert.equal(Object.hasOwn(marker, 'location'), false);
    assert.equal(Object.hasOwn(marker, 'exactLocation'), false);
    assert.equal(
      marker.description,
      'Updated details for the map popup and public link.',
    );
    const resolved = await api(actors.stranger, `${path}/close`, 'POST');
    assert.equal(resolved.status, 200, JSON.stringify(resolved.body));
    assert.equal(resolved.body.announcement.status, 'Resolved');
    assert(
      !(await api(null, query)).body.items.some(
        (item) => item.id === request.id,
      ),
    );
    assert(
      !(await api(actors.volunteer, '/announcements')).body.items.some(
        (item) => item.id === request.id,
      ),
    );
    assert.equal((await api(null, path)).body.announcement.status, 'Resolved');
    assert.equal(
      (await api(actors.stranger, '/announcements/mine')).body.items.find(
        (item) => item.id === request.id,
      ).status,
      'Resolved',
    );
    const republished = await api(
      actors.stranger,
      `${path}/republish`,
      'POST',
      {},
    );
    assert.equal(republished.status, 200, JSON.stringify(republished.body));
    assert.equal(republished.body.announcement.status, 'Active');
    assert.equal((await api(actors.stranger, path, 'DELETE')).status, 200);
    assert.equal((await api(null, path)).body.code, 'ANNOUNCEMENT_UNAVAILABLE');
  });

  void it('returns every viewport marker in pages, including points outside the initial radius', async () => {
    const title = 'Viewport pagination fixture';
    try {
      await db.manager.insert(
        Announcement,
        Array.from({ length: 501 }, () => ({
          type: 'HelpRequest',
          title,
          description: 'A request visible in the new map viewport.',
          categoryId: 1,
          userId: actors.stranger.id,
          latitude: 51.5,
          longitude: 31.5,
          approxLatitude: 51.501,
          approxLongitude: 31.501,
          status: 'Active',
          datePosted: new Date(),
          expiresAt: new Date(Date.now() + 86400000),
        })),
      );
      const query =
        '/announcements/map?lat=50.45&lng=30.52&radius=1&north=51.51&south=51.49&east=31.51&west=31.49';
      const first = await api(actors.stranger, query);
      assert.equal(first.status, 200, JSON.stringify(first.body));
      assert.equal(first.body.total, 501);
      assert.equal(first.body.items.length, 500);
      assert.equal(first.body.hasMore, true);
      const second = await api(actors.stranger, `${query}&page=2`);
      assert.equal(second.body.items.length, 1);
      assert.equal(second.body.hasMore, false);
      assert.equal(
        new Set(
          [...first.body.items, ...second.body.items].map((item) => item.id),
        ).size,
        501,
      );
      assert.equal(
        (await api(null, '/announcements/map?lat=50&lng=30&radius=1&north=51'))
          .status,
        400,
      );
      assert.equal(
        (
          await api(
            null,
            '/announcements/map?lat=50&lng=30&radius=1&north=49&south=51&east=31&west=29',
          )
        ).status,
        400,
      );
    } finally {
      await db.manager.delete(Announcement, { title });
    }
  });

  void it('persists profile edits and privacy/radius settings while keeping phone hidden from non-partners', async () => {
    assert.equal(
      (await api(null, '/profile', 'PATCH', { firstName: 'Guest' })).status,
      401,
    );
    const changed = await api(actors.stranger, '/profile', 'PATCH', {
      firstName: 'Olena',
      lastName: 'Shevchenko',
      phoneNumber: '+380671234567',
      defaultSearchRadiusKm: 25,
      showPhoneToConfirmedPartner: true,
    });
    assert.equal(changed.status, 200, JSON.stringify(changed.body));
    const ownProfile = (await api(actors.stranger, '/profile')).body;
    assert.equal(ownProfile.firstName, 'Olena');
    assert.equal(ownProfile.defaultSearchRadiusKm, 25);
    assert.equal(ownProfile.showPhoneToConfirmedPartner, true);
    const me = (await api(actors.stranger, '/auth/me')).body.user;
    assert.equal(me.defaultSearchRadiusKm, 25);
    const publicProfile = await api(
      actors.volunteer,
      `/users/${actors.stranger.id}`,
    );
    assert.equal(publicProfile.body.name, 'Olena Shevchenko');
    // no active InProgress partnership -> phone stays strictly null even when opted in (SRS 3.2.15.3)
    assert.equal(publicProfile.body.phoneNumber, null);
    assert.equal(publicProfile.body.phoneHidden, true);
    // the e-mail stays private (SRS)
    assert.equal(publicProfile.body.email, undefined);
    // invalid defaultSearchRadiusKm rejected
    assert.equal(
      (
        await api(actors.stranger, '/profile', 'PATCH', {
          defaultSearchRadiusKm: 3,
        })
      ).status,
      400,
    );
    assert.equal(
      (
        await api(actors.stranger, '/profile', 'PATCH', {
          firstName: '',
          phoneNumber: 'invalid',
        })
      ).status,
      400,
    );
    assert.equal(
      (await api(null, `/users/${actors.stranger.id}`)).body.name,
      'Olena Shevchenko',
    );
    assert.equal(
      (await api(null, `/users/${actors.stranger.id}`)).body.phoneNumber,
      null,
    );
  });

  async function statsActor(email, role) {
    const user = await db.manager.save(
      User,
      db.manager.create(User, {
        firstName: 'Stats',
        lastName: 'User',
        email,
        role,
        isConfirmedEmail: true,
        password: await bcrypt.hash('HelpRadarTest123', 4),
      }),
    );
    await db.manager.save(role === 'volunteer' ? Volunteer : PersonInNeed, {
      userId: user.id,
      city: 'Київ',
    });
    const login = await api(null, '/auth/login', 'POST', {
      email,
      password: 'HelpRadarTest123',
    });
    assert.equal(login.status, 200);
    return {
      id: user.id,
      cookie: login.response.headers.get('set-cookie').split(';')[0],
    };
  }

  async function stats(actor, period = 'all') {
    const result = await api(actor, `/profile/statistics?period=${period}`);
    assert.equal(result.status, 200, JSON.stringify(result.body));
    return result.body;
  }

  void it('keeps the first volunteer response and counts each send across periods', async () => {
    const author = await statsActor('author@example.test', 'person_in_need');
    const helper = await statsActor('helper@example.test', 'volunteer');
    const request = await announcement(author);
    const offer = await announcement(helper, 'Available to help');
    await db.query(
      `UPDATE announcements
      SET created_at = now() - interval '31 days',
          date_posted = now() - interval '31 days',
          expires_at = now() + interval '1 day'
      WHERE id IN ($1, $2)`,
      [request.id, offer.id],
    );
    for (const actor of [author, helper]) {
      assert.equal((await stats(actor, '30d')).hasPeriodActivity, true);
    }
    const invite = await api(
      author,
      `/announcements/${offer.id}/request-help`,
      'POST',
      { requestId: request.id },
    );
    assert.equal(invite.status, 201);
    assert.equal(
      (await stats(author)).personInNeed.avgFirstResponseHours,
      null,
    );
    assert.equal((await stats(helper)).volunteer.responsesSent, 0);
    assert.equal(
      (await api(helper, `/help/${invite.body.id}/decline`, 'POST')).status,
      200,
    );

    const send = () =>
      api(helper, `/announcements/${request.id}/respond`, 'POST');
    const first = await send();
    assert.equal(first.status, 201);
    await db.query(
      `UPDATE volunteer_response_events r
      SET sent_at = a.created_at + interval '1 hour'
      FROM announcements a WHERE r.announcement_id = a.id AND a.id = $1`,
      [request.id],
    );
    assert.equal(
      (await api(helper, `/help/${first.body.id}/withdraw`, 'POST')).status,
      200,
    );
    const second = await send();
    assert.equal(second.status, 201);
    assert.equal(second.body.id, first.body.id);
    assert.equal((await send()).status, 409);
    assert.equal((await stats(author)).personInNeed.avgFirstResponseHours, 1);
    assert.equal((await stats(helper, '30d')).volunteer.responsesSent, 1);
    assert.equal((await stats(helper)).volunteer.responsesSent, 2);
    assert.equal(
      (await api(null, `/users/${helper.id}`)).body.statistics.requestsCount,
      2,
    );
  });

  void it('counts new funds on an extended gathering and excludes refunds', async () => {
    const author = await statsActor('funds@example.test', 'volunteer');
    const created = await api(author, '/gatherings', 'POST', {
      title: 'Winter supplies',
      description: 'Warm blankets and food parcels for families.',
      whoNeedsHelp: 'Displaced families',
      whereSpent: 'Blankets and food',
      categoryId: 1,
      goal: 1000,
      collected: 200,
      jarUrl: 'https://send.monobank.ua/jar/65432',
    });
    assert.equal(created.status, 201);
    const id = created.body.gathering.id;
    await db.query(
      `UPDATE gatherings SET created_at = now() - interval '31 days',
      expires_at = now() + interval '1 day' WHERE id = $1`,
      [id],
    );
    const recent = async () => (await stats(author, '30d')).gatherings;
    assert.equal((await stats(author, '30d')).hasPeriodActivity, true);
    assert.deepEqual(await recent(), {
      created: 0,
      active: 1,
      closed: 0,
      fundsRaised: 0,
    });
    const invoice = await api(null, '/payments/create', 'POST', {
      gatheringId: id,
      amount: 100,
    });
    assert.equal(invoice.status, 201);
    const { invoiceId } = invoice.body;
    const sync = async (status, ago) => {
      mono.state[invoiceId] = {
        invoiceId,
        status,
        amount: 10000,
        ccy: 980,
        modifiedDate: new Date(Date.now() - ago).toISOString(),
      };
      assert.equal(
        (await api(null, `/payments/${invoiceId}/status`)).body.status,
        status,
      );
    };
    await sync('success', 2000);
    assert.equal((await recent()).fundsRaised, 100);
    for (const collected of [250, 240, 240]) {
      assert.equal(
        (await api(author, `/gatherings/${id}`, 'PATCH', { collected })).status,
        200,
      );
    }
    assert.equal((await recent()).fundsRaised, 140);
    assert.equal((await stats(author)).gatherings.fundsRaised, 340);
    assert.equal((await stats(author, '12m')).gatherings.fundsRaised, 340);
    await sync('reversed', 1000);
    assert.equal((await recent()).fundsRaised, 40);
    assert.equal(
      (await api(null, `/users/${author.id}`)).body.statistics.fundsRaised,
      240,
    );
  });

  void it('backfills only surviving volunteer sends and successful payment dates on upgrade', async () => {
    const runner = db.createQueryRunner();
    await runner.connect();
    try {
      await runner.startTransaction();
      const migration = new AddProfileActivityHistory1796700000000();
      await migration.down(runner);
      await runner.query(
        "UPDATE gathering_donations SET status = 'success' WHERE invoice_id = 'inv1'",
      );
      await migration.up(runner);
      const expected =
        await runner.query(`SELECT announcement_id, volunteer_id, date_created AS sent_at
        FROM help_responses WHERE initiated_by = 'volunteer' ORDER BY announcement_id, volunteer_id`);
      assert(expected.length > 0);
      assert.deepEqual(
        await runner.query(`SELECT announcement_id, volunteer_id, sent_at
        FROM volunteer_response_events ORDER BY announcement_id, volunteer_id`),
        expected,
      );
      const [payment] = await runner.query(
        "SELECT paid_at, last_modified_date FROM gathering_donations WHERE invoice_id = 'inv1'",
      );
      assert(payment.paid_at);
      assert.deepEqual(payment.paid_at, payment.last_modified_date);
    } finally {
      try {
        if (runner.isTransactionActive) await runner.rollbackTransaction();
      } finally {
        await runner.release();
      }
    }
  });

  void it('aggregates personal statistics by period and exposes public profile statistics (SRS 3.2.13, 3.2.15)', async () => {
    assert.equal((await api(null, '/profile/statistics')).status, 401);
    assert.equal(
      (await api(actors.volunteer, '/profile/statistics?period=7d')).status,
      400,
    );

    const idleActor = await statsActor('idle-stats@example.test', 'volunteer');
    const idleStats = await api(idleActor, '/profile/statistics?period=all');
    assert.equal(idleStats.status, 200, JSON.stringify(idleStats.body));
    assert.equal(idleStats.body.hasAnyActivity, false);
    assert.equal(idleStats.body.hasPeriodActivity, false);
    assert.equal(idleStats.body.monthly.length, 12);
    assert.equal(idleStats.body.volunteer.averageRating, null);

    // Create and close a gathering so closedGatherings and fundsRaised are verified too
    const statsGathering = await api(actors.volunteer, '/gatherings', 'POST', {
      title: 'Winter supplies',
      description: 'Warm blankets and food parcels for families.',
      whoNeedsHelp: 'Displaced families',
      whereSpent: 'Blankets and food',
      categoryId: 1,
      goal: 1000,
      collected: 500,
      jarUrl: 'https://send.monobank.ua/jar/99999',
    });
    assert.equal(
      statsGathering.status,
      201,
      JSON.stringify(statsGathering.body),
    );
    const closedGathering = await api(
      actors.volunteer,
      `/gatherings/${statsGathering.body.gathering.id}/close`,
      'POST',
    );
    assert.equal(
      closedGathering.status,
      200,
      JSON.stringify(closedGathering.body),
    );

    // Active volunteer statistics across all three periods
    const vAll = await api(actors.volunteer, '/profile/statistics?period=all');
    assert.equal(vAll.status, 200, JSON.stringify(vAll.body));
    assert.equal(vAll.body.role, 'volunteer');
    assert.equal(vAll.body.period, 'all');
    assert.equal(vAll.body.hasAnyActivity, true);
    assert.equal(vAll.body.hasPeriodActivity, true);
    assert.equal(vAll.body.personInNeed, null);
    assert(vAll.body.volunteer.responsesSent >= 1);
    assert(vAll.body.volunteer.helpCompleted >= 1);
    assert(vAll.body.volunteer.reviewsReceived >= 1);
    assert(vAll.body.volunteer.averageRating >= 1);
    assert(vAll.body.gatherings.created >= 2);
    assert(vAll.body.gatherings.closed >= 1);
    assert(vAll.body.gatherings.fundsRaised >= 540);
    assert.equal(vAll.body.monthly.length, 12);
    const vMonthlySum = vAll.body.monthly.reduce(
      (sum, row) => sum + row.completedHelp,
      0,
    );
    assert.equal(vMonthlySum, vAll.body.volunteer.helpCompleted);
    const vClosedGatheringsMonthly = vAll.body.monthly.reduce(
      (sum, row) => sum + row.closedGatherings,
      0,
    );
    assert.equal(vClosedGatheringsMonthly, vAll.body.gatherings.closed);

    // Person in need statistics
    const p30 = await api(actors.requester, '/profile/statistics?period=30d');
    assert.equal(p30.status, 200, JSON.stringify(p30.body));
    assert.equal(p30.body.role, 'person_in_need');
    assert.equal(p30.body.period, '30d');
    assert.equal(p30.body.hasAnyActivity, true);
    assert.equal(p30.body.hasPeriodActivity, true);
    assert.equal(p30.body.volunteer, null);
    assert(p30.body.personInNeed.requestsCreated >= 1);
    assert(p30.body.personInNeed.completedRequests >= 1);
    assert(
      p30.body.personInNeed.helpReceived >=
        p30.body.personInNeed.completedRequests,
    );
    assert.notEqual(p30.body.personInNeed.avgFirstResponseHours, null);
    assert.equal(p30.body.monthly.length, 12);

    const p12 = await api(actors.requester, '/profile/statistics?period=12m');
    assert.equal(p12.status, 200, JSON.stringify(p12.body));
    assert.equal(
      p12.body.monthly.reduce((sum, row) => sum + row.completedHelp, 0),
      p12.body.personInNeed.helpReceived,
    );

    // Public profile statistics summary (SRS 3.2.15.3)
    const vPub = await api(null, `/users/${actors.volunteer.id}`);
    assert.equal(vPub.status, 200);
    assert.deepEqual(vPub.body.statistics, {
      helpCompleted: vAll.body.volunteer.helpCompleted,
      requestsCount: vAll.body.volunteer.responsesSent,
      gatheringsCount: vAll.body.gatherings.created,
      fundsRaised: vAll.body.gatherings.fundsRaised,
    });

    const pPub = await api(null, `/users/${actors.requester.id}`);
    assert.equal(pPub.status, 200);
    assert.equal(
      pPub.body.statistics.helpCompleted,
      p12.body.personInNeed.helpReceived,
    );
    assert.equal(
      pPub.body.statistics.requestsCount,
      p12.body.personInNeed.requestsCreated,
    );
  });

  void it('SRS 3.2.8–3.2.9: searches Cyrillic words across fields before filtering the list and map', async () => {
    const first = await announcement(
      actors.stranger,
      'Потрібна допомога сім’ї',
    );
    const second = await announcement(
      actors.stranger,
      'Потрібна підтримка родині',
    );
    await db.query(
      `UPDATE announcements SET description = repeat('слово ', 40) || 'Допомога сім''ї',
      category_id = 2, is_urgent = true WHERE id = $1`,
      [second.id],
    );
    const q = encodeURIComponent('ДОПОМОГА СІМʼЇ');
    const params = `q=${q}&categoryIds=1,2&lat=50.45&lng=30.52&radius=5`;
    for (const path of ['/announcements', '/announcements/map']) {
      const result = await api(null, `${path}?${params}`);
      assert.equal(result.status, 200, JSON.stringify(result.body));
      assert.equal(result.body.total, 2);
      assert.deepEqual(
        result.body.items.map((i) => i.id),
        [first.id, second.id],
      );
      const urgent = await api(null, `${path}?${params}&urgentOnly=true`);
      assert.deepEqual(
        urgent.body.items.map((i) => i.id),
        [second.id],
      );
      if (path === '/announcements')
        assert.match(urgent.body.items[0].excerpt, /Допомога/);
      assert.equal(
        (await api(null, `${path}?${params}&dateTo=2000-01-01`)).body.total,
        0,
      );
    }
    for (const param of [
      'q=x',
      'q=' + 'а'.repeat(101),
      'categoryIds=2,x',
      'urgentOnly=no',
      'status=Hidden',
      'dateFrom=2026-02-30',
      'dateFrom=2026-03-02&dateTo=2026-03-01',
    ]) {
      assert.equal(
        (await api(null, '/announcements?' + param)).status,
        400,
        param,
      );
    }
    await db.query("UPDATE announcements SET status = 'Closed' WHERE id = $1", [
      first.id,
    ]);
    assert.equal((await api(null, `/announcements?q=${q}`)).body.total, 1);
    const mine = await api(
      actors.stranger,
      `/announcements/mine?q=${q}&status=Closed`,
    );
    assert.deepEqual(
      mine.body.items.map((i) => i.id),
      [first.id],
    );
  });

  void it('SRS 3.2.8–3.2.9: applies Kyiv dates, ranks equal matches by distance and paginates the result', async () => {
    const title = 'Питна вода для громади';
    const records = Array.from({ length: 23 }, (_, i) => ({
      type: 'HelpRequest',
      title,
      description: 'Потрібна доставка до будинку.',
      categoryId: (i % 2) + 1,
      userId: actors.stranger.id,
      latitude: 50,
      longitude: 30,
      approxLatitude: 50 + i / 1000,
      approxLongitude: 30,
      status: 'Active',
      datePosted: new Date(
        i === 21
          ? '2026-03-28T21:59:59Z'
          : i === 22
            ? '2026-03-29T21:00:00Z'
            : '2026-03-28T22:00:00Z',
      ),
      expiresAt: new Date(Date.now() + 86400000),
    }));
    try {
      await db.manager.insert(Announcement, records);
      const query =
        '/announcements?q=ВОДА доставка&dateFrom=2026-03-29&dateTo=2026-03-29&categoryIds=1&categoryIds=2&lat=50&lng=30&radius=5';
      const first = await api(null, query);
      const last = await api(null, query + '&page=2');
      assert.equal(first.status, 200, JSON.stringify(first.body));
      assert.equal(first.body.total, 21);
      assert.equal(first.body.items.length, 20);
      assert.equal(first.body.hasMore, true);
      assert.equal(last.body.items.length, 1);
      assert.equal(last.body.hasMore, false);
      assert.deepEqual(
        [...first.body.items, ...last.body.items].map(
          (item) => item.approxLocation.latitude,
        ),
        records.slice(0, 21).map((row) => row.approxLatitude),
      );
      assert.equal((await api(null, query + '&urgentOnly=true')).body.total, 0);
      assert.equal((await api(null, query + '&type=helpOffer')).body.total, 0);
    } finally {
      await db.manager.delete(Announcement, { title });
    }
  });

  void it('SRS 3.2.25: searches gatherings by category and restricts public statuses', async () => {
    const author = actors.otherVolunteer;
    const created = await api(author, '/gatherings', 'POST', {
      title: 'Запаси на зиму',
      description: 'Допомога на зимовий період для родин.',
      whoNeedsHelp: 'Місцеві родини',
      whereSpent: 'Запаси',
      categoryId: 1,
      goal: 5000,
      collected: 0,
      jarUrl: 'https://send.monobank.ua/jar/12345',
      isUrgent: true,
    });
    assert.equal(created.status, 201, JSON.stringify(created.body));
    const id = created.body.gathering.id;
    const params = 'q=ЇЖА&categoryIds=1&urgentOnly=true';
    const publicList = await api(null, '/gatherings?' + params);
    assert.ok(publicList.body.items.some((i) => i.id === id));
    assert.ok(
      (
        await api(author, '/gatherings/mine?q=зимовий&status=Active')
      ).body.items.some((i) => i.id === id),
    );
    assert.deepEqual(
      (await api(author, '/gatherings/mine?q=немаєзбігів')).body.items,
      [],
    );
    await api(author, `/gatherings/${id}/close`, 'POST');
    const result = await api(
      null,
      '/gatherings?q=Food&categoryIds=1&status=Closed',
    );
    assert.equal(result.status, 200, JSON.stringify(result.body));
    assert.ok(result.body.items.some((i) => i.id === id));
    assert.ok(result.body.items.every((i) => i.status === 'Closed'));
    assert.equal((await api(null, '/gatherings?status=Hidden')).status, 400);
  });
});
