import { AppException } from '../../common/errors';
import { Gathering } from '../gatherings/entities/gathering.entity';
import { GatheringDonation } from './entities/gathering-donation.entity';
import { PaymentsService } from './payments.service';

describe('PaymentsService', () => {
  let service: PaymentsService;
  let donation: GatheringDonation;
  let gathering: { id: number; cardCollected: number };
  let mono: {
    isConfigured: boolean;
    verifySignature: jest.Mock;
    createInvoice: jest.Mock;
    getInvoiceStatus: jest.Mock;
  };
  let donations: { findOneBy: jest.Mock };
  let manager: {
    findOne: jest.Mock;
    save: jest.Mock;
    increment: jest.Mock;
    decrement: jest.Mock;
  };

  const raw = (body: object) => Buffer.from(JSON.stringify(body));
  const event = (changes: object = {}) => ({
    invoiceId: 'inv1',
    status: 'success',
    amount: 10000,
    ccy: 980,
    reference: donation.reference,
    modifiedDate: '2026-12-02T12:00:05Z',
    ...changes,
  });
  const deliver = (changes: object = {}) =>
    service.handleWebhook(raw(event(changes)), 'signature');

  beforeEach(() => {
    donation = {
      id: 1,
      reference: '6f8c8e0e-3d8c-4a52-9a43-2f6f3d1a9b11',
      invoiceId: 'inv1',
      gatheringId: 7,
      amount: 100,
      ccy: 980,
      status: 'created',
      failureReason: null,
      lastModifiedDate: null,
    } as GatheringDonation;
    gathering = { id: 7, cardCollected: 20 };
    mono = {
      isConfigured: true,
      verifySignature: jest.fn(async () => true),
      createInvoice: jest.fn(),
      getInvoiceStatus: jest.fn(),
    };
    donations = { findOneBy: jest.fn(async () => donation) };
    // the row lock is modelled by the fact that the "database" is this single object
    manager = {
      findOne: jest.fn(async () => donation),
      save: jest.fn(async (row: GatheringDonation) => row),
      increment: jest.fn(
        async (
          _type: unknown,
          _where: unknown,
          _column: string,
          by: number,
        ) => {
          gathering.cardCollected += by;
        },
      ),
      decrement: jest.fn(
        async (
          _type: unknown,
          _where: unknown,
          _column: string,
          by: number,
        ) => {
          gathering.cardCollected -= by;
        },
      ),
    };
    service = new PaymentsService(
      {} as never,
      donations as never,
      { transaction: async (work: any) => work(manager) } as never,
      mono as never,
      { monobank: { redirectUrl: '', webhookUrl: '' } } as never,
    );
  });

  it('does not let the author donate to their own gathering', async () => {
    const gatherings = {
      findOne: jest.fn(async () => ({
        id: 7,
        title: 'Hospital',
        status: 'Active',
        expiresAt: new Date(Date.now() + 60_000),
        user: { id: 3, blockedUntil: null },
      })),
    };
    const create = jest.fn();
    service = new PaymentsService(
      gatherings as never,
      { create, save: jest.fn() } as never,
      {} as never,
      mono as never,
      { monobank: { redirectUrl: '', webhookUrl: '' } } as never,
    );
    await expect(
      service.create({ gatheringId: 7, amount: 100 }, { id: 3 } as never),
    ).rejects.toMatchObject({ code: 'PAYMENT_OWN_GATHERING' });
    expect(create).not.toHaveBeenCalled();
    expect(mono.createInvoice).not.toHaveBeenCalled();
  });

  it('rejects a webhook with an invalid signature without touching the data', async () => {
    mono.verifySignature.mockResolvedValue(false);
    await expect(deliver()).rejects.toMatchObject({
      code: 'WEBHOOK_SIGNATURE_INVALID',
    });
    expect(manager.save).not.toHaveBeenCalled();
    expect(gathering.cardCollected).toBe(20);
  });

  it('rejects a webhook without the X-Sign header or a body', async () => {
    await expect(
      service.handleWebhook(raw(event()), undefined),
    ).rejects.toThrow(AppException);
    await expect(service.handleWebhook(undefined, 'sig')).rejects.toThrow(
      AppException,
    );
    expect(mono.verifySignature).not.toHaveBeenCalled();
  });

  it('asks monobank to retry when the public key cannot be loaded', async () => {
    mono.verifySignature.mockRejectedValue(new Error('down'));
    await expect(deliver()).rejects.toMatchObject({
      code: 'PAYMENT_UNAVAILABLE',
    });
  });

  it('credits the gathering once when the donation becomes success', async () => {
    await deliver();
    expect(donation.status).toBe('success');
    expect(donation.lastModifiedDate).toEqual(new Date('2026-12-02T12:00:05Z'));
    expect(gathering.cardCollected).toBe(120);
    expect(manager.increment).toHaveBeenCalledWith(
      Gathering,
      { id: 7 },
      'cardCollected',
      100,
    );
  });

  it('does not credit again when the same success webhook is delivered twice', async () => {
    await deliver();
    await deliver();
    expect(gathering.cardCollected).toBe(120);
    expect(manager.increment).toHaveBeenCalledTimes(1);
  });

  it('does not credit again for a success with a newer date once the donation is paid', async () => {
    await deliver();
    await deliver({ modifiedDate: '2026-12-02T12:30:00Z' });
    expect(gathering.cardCollected).toBe(120);
    expect(donation.lastModifiedDate).toEqual(new Date('2026-12-02T12:30:00Z'));
    expect(donation.paidAt).toEqual(new Date('2026-12-02T12:00:05Z'));
  });

  it('serialises parallel deliveries of the same success', async () => {
    // findOne takes the lock: the second transaction waits for the first one to end
    let release = Promise.resolve();
    const transaction = async (work: any) => {
      const previous = release;
      let done!: () => void;
      release = new Promise<void>((resolve) => (done = resolve));
      await previous;
      try {
        return await work(manager);
      } finally {
        done();
      }
    };
    service = new PaymentsService(
      {} as never,
      donations as never,
      { transaction } as never,
      mono as never,
      { monobank: {} } as never,
    );
    await Promise.all([deliver(), deliver(), deliver()]);
    expect(gathering.cardCollected).toBe(120);
  });

  it('ignores an event that is older than or as old as the stored one', async () => {
    donation.status = 'processing';
    donation.lastModifiedDate = new Date('2026-12-02T12:00:05Z');
    await deliver({ modifiedDate: '2026-12-02T12:00:05Z' });
    await deliver({ modifiedDate: '2026-12-02T11:59:00Z' });
    expect(donation.status).toBe('processing');
    expect(manager.save).not.toHaveBeenCalled();
    expect(gathering.cardCollected).toBe(20);
  });

  it('does not let a late non-success status undo a paid donation', async () => {
    await deliver();
    await deliver({
      status: 'processing',
      modifiedDate: '2026-12-02T12:10:00Z',
    });
    expect(donation.status).toBe('success');
    expect(gathering.cardCollected).toBe(120);
  });

  it('takes the sum back once when a paid donation is reversed', async () => {
    await deliver();
    await deliver({ status: 'reversed', modifiedDate: '2026-12-02T13:00:00Z' });
    await deliver({ status: 'reversed', modifiedDate: '2026-12-02T13:00:00Z' });
    expect(donation.status).toBe('reversed');
    expect(gathering.cardCollected).toBe(20);
    expect(manager.decrement).toHaveBeenCalledTimes(1);
  });

  it('records a failure without crediting', async () => {
    await deliver({ status: 'failure', failureReason: 'Card declined' });
    expect(donation.status).toBe('failure');
    expect(donation.failureReason).toBe('Card declined');
    expect(gathering.cardCollected).toBe(20);
  });

  it('does not credit an event whose amount, currency or reference differs', async () => {
    await deliver({ amount: 100 });
    await deliver({ ccy: 840 });
    await deliver({ reference: 'someone-else' });
    expect(donation.status).toBe('created');
    expect(gathering.cardCollected).toBe(20);
  });

  it('answers 200 for an unknown invoice', async () => {
    donations.findOneBy.mockResolvedValue(null);
    await expect(deliver({ invoiceId: 'nope' })).resolves.toBeUndefined();
    expect(manager.save).not.toHaveBeenCalled();
  });

  describe('syncStatus', () => {
    it('applies the status read from monobank with the same idempotence', async () => {
      mono.getInvoiceStatus.mockResolvedValue(event());
      await expect(service.syncStatus('inv1')).resolves.toEqual({
        invoiceId: 'inv1',
        status: 'success',
      });
      await service.syncStatus('inv1');
      await deliver();
      expect(gathering.cardCollected).toBe(120);
    });

    it('does not accept a malformed or unknown invoice id', async () => {
      await expect(service.syncStatus('../etc')).rejects.toMatchObject({
        code: 'PAYMENT_NOT_FOUND',
      });
      donations.findOneBy.mockResolvedValue(null);
      await expect(service.syncStatus('unknown')).rejects.toMatchObject({
        code: 'PAYMENT_NOT_FOUND',
      });
      expect(mono.getInvoiceStatus).not.toHaveBeenCalled();
    });
  });
});
