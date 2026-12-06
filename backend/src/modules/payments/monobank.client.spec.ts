import { generateKeyPairSync, sign, type KeyObject } from 'node:crypto';
import { MonobankClient } from './monobank.client';

/** monobank hands out the public key as base64 of its PEM text. */
const pubkeyAnswer = (key: KeyObject) => ({
  key: Buffer.from(
    key.export({ type: 'spki', format: 'pem' }).toString(),
  ).toString('base64'),
});
const newPair = () => generateKeyPairSync('ec', { namedCurve: 'P-256' });
const signBody = (body: Buffer, privateKey: KeyObject) =>
  sign('sha256', body, privateKey).toString('base64');

describe('MonobankClient.verifySignature', () => {
  const body = Buffer.from(
    JSON.stringify({ invoiceId: 'inv1', status: 'success', amount: 10000 }),
  );
  let pair = newPair();
  let served: KeyObject;
  let fetchMock: jest.SpiedFunction<typeof fetch>;
  let client: MonobankClient;

  beforeEach(() => {
    jest.useFakeTimers({ doNotFake: ['nextTick', 'setImmediate'] });
    jest.setSystemTime(new Date('2026-12-02T12:00:00Z'));
    pair = newPair();
    served = pair.publicKey;
    fetchMock = jest
      .spyOn(globalThis, 'fetch')
      .mockImplementation(() =>
        Promise.resolve(
          new Response(JSON.stringify(pubkeyAnswer(served)), { status: 200 }),
        ),
      );
    client = new MonobankClient({
      monobank: {
        apiUrl: 'https://api.monobank.test',
        token: 'secret-token',
      },
    } as never);
  });

  afterEach(() => {
    jest.useRealTimers();
    jest.restoreAllMocks();
  });

  it('accepts a body signed with the key of monobank', async () => {
    await expect(
      client.verifySignature(body, signBody(body, pair.privateKey)),
    ).resolves.toBe(true);
    const [url, init] = fetchMock.mock.calls[0];
    expect(url).toBe('https://api.monobank.test/api/merchant/pubkey');
    const headers = (init as { headers: Record<string, string> }).headers;
    expect(headers['X-Token']).toBe('secret-token');
  });

  it('rejects a changed body', async () => {
    const signature = signBody(body, pair.privateKey);
    await expect(
      client.verifySignature(Buffer.from(`${body.toString()} `), signature),
    ).resolves.toBe(false);
  });

  it('rejects a signature made with another key', async () => {
    await expect(
      client.verifySignature(body, signBody(body, newPair().privateKey)),
    ).resolves.toBe(false);
  });

  it('rejects garbage instead of throwing', async () => {
    await expect(
      client.verifySignature(body, '%%%not-base64%%%'),
    ).resolves.toBe(false);
    await expect(client.verifySignature(body, '')).resolves.toBe(false);
  });

  it('downloads the key once and keeps it in memory', async () => {
    const signature = signBody(body, pair.privateKey);
    await client.verifySignature(body, signature);
    await client.verifySignature(body, signature);
    await client.verifySignature(body, signature);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('downloads the key again after a rotation', async () => {
    await client.verifySignature(body, signBody(body, pair.privateKey));
    const rotated = newPair();
    served = rotated.publicKey;
    jest.advanceTimersByTime(61_000);
    await expect(
      client.verifySignature(body, signBody(body, rotated.privateKey)),
    ).resolves.toBe(true);
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it('does not let forged signatures flood monobank with key downloads', async () => {
    const forged = signBody(body, newPair().privateKey);
    for (let i = 0; i < 5; i++)
      await expect(client.verifySignature(body, forged)).resolves.toBe(false);
    expect(fetchMock).toHaveBeenCalledTimes(1);
  });

  it('keeps the token out of errors', async () => {
    fetchMock.mockResolvedValue(
      new Response(JSON.stringify({ errCode: 'BAD', errText: 'nope' }), {
        status: 403,
      }),
    );
    const error = await client
      .verifySignature(body, 'AAAA')
      .catch((e: Error) => e);
    expect((error as Error).message).toContain('HTTP 403');
    expect((error as Error).message).not.toContain('secret-token');
  });
});
