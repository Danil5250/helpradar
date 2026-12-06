import { StreamChat } from 'stream-chat';
import {
  CHAT_FILE_EXTENSIONS,
  CHAT_FILE_TYPES,
  CHAT_IMAGE_EXTENSIONS,
  CHAT_IMAGE_TYPES,
  MAX_CHAT_FILE_BYTES,
} from './chat.constants';
import { StreamGateway } from './stream-gateway.service';

jest.mock('stream-chat', () => ({ StreamChat: jest.fn() }));

/** SRS 3.2.17: the upload limits are enforced by the chat service itself, not only by the web client. */
describe('StreamGateway upload limits', () => {
  let client: Record<string, jest.Mock>;

  beforeEach(() => {
    client = {
      listChannelTypes: jest.fn(async () => ({
        channel_types: { helpradar: {} },
      })),
      createChannelType: jest.fn(),
      updateChannelType: jest.fn(),
      updateAppSettings: jest.fn(),
      upsertUser: jest.fn(),
      createToken: jest.fn(() => 'token'),
      setBaseURL: jest.fn(),
    };
    (StreamChat as unknown as jest.Mock).mockImplementation(() => client);
  });

  async function configured() {
    const gateway = new StreamGateway({
      stream: { apiKey: 'key', apiSecret: 'secret', baseUrl: '' },
    } as never);
    await gateway.createSession({
      id: 'user-1',
      name: 'Test',
      help_role: 'volunteer',
    });
    expect(client.updateAppSettings).toHaveBeenCalledTimes(1);
    return client.updateAppSettings.mock.calls[0][0] as {
      image_upload_config: {
        allowed_file_extensions: string[];
        allowed_mime_types: string[];
        size_limit: number;
      };
      file_upload_config: {
        allowed_file_extensions: string[];
        allowed_mime_types: string[];
        size_limit: number;
      };
    };
  }

  it('limits every photo and file to 10 MB', async () => {
    const settings = await configured();
    expect(MAX_CHAT_FILE_BYTES).toBe(10 * 1024 * 1024);
    expect(settings.image_upload_config.size_limit).toBe(MAX_CHAT_FILE_BYTES);
    expect(settings.file_upload_config.size_limit).toBe(MAX_CHAT_FILE_BYTES);
  });

  it('allows only JPEG, PNG and WebP as photos', async () => {
    const settings = await configured();
    expect(settings.image_upload_config.allowed_file_extensions).toEqual([
      '.jpg',
      '.jpeg',
      '.png',
      '.webp',
    ]);
    expect(settings.image_upload_config.allowed_mime_types).toEqual(
      CHAT_IMAGE_TYPES,
    );
  });

  it('allows the documents of the SRS and the photos as files', async () => {
    const settings = await configured();
    const { allowed_file_extensions: extensions, allowed_mime_types: types } =
      settings.file_upload_config;
    for (const extension of [
      '.pdf',
      '.doc',
      '.docx',
      '.txt',
      ...CHAT_IMAGE_EXTENSIONS,
    ])
      expect(extensions).toContain(extension);
    expect(extensions).toEqual([
      ...CHAT_IMAGE_EXTENSIONS,
      ...CHAT_FILE_EXTENSIONS,
    ]);
    expect(types).toEqual([...CHAT_IMAGE_TYPES, ...CHAT_FILE_TYPES]);
  });

  it('never allows files that run code in the browser or on the computer', async () => {
    const settings = await configured();
    const all = [
      ...settings.image_upload_config.allowed_file_extensions,
      ...settings.file_upload_config.allowed_file_extensions,
      ...settings.image_upload_config.allowed_mime_types,
      ...settings.file_upload_config.allowed_mime_types,
    ].join(' ');
    for (const dangerous of [
      '.exe',
      '.html',
      '.htm',
      '.svg',
      '.js',
      '.bat',
      'text/html',
      'image/svg+xml',
      'application/javascript',
    ])
      expect(all).not.toContain(dangerous);
  });

  it('does not reach Stream at all without keys', async () => {
    const gateway = new StreamGateway({
      stream: { apiKey: '', apiSecret: '', baseUrl: '' },
    } as never);
    await expect(
      gateway.createSession({
        id: 'user-1',
        name: 'Test',
        help_role: 'volunteer',
      }),
    ).rejects.toMatchObject({ code: 'CHAT_UNAVAILABLE' });
    expect(StreamChat).not.toHaveBeenCalled();
  });
});
