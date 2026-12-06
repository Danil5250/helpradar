import { describe, expect, it, vi } from 'vitest';
import { acceptOf, formatFileSize, formatNames, maxMegabytes, uploadProblem, withKnownType, downloadFile, pickFiles } from '../utils/files';

describe('allowed upload formats', () => {
  const pdf = { name: 'list.PDF', type: 'application/pdf', size: 1000 };

  it('requires both the extension and the type to be allowed', () => {
    expect(uploadProblem(pdf, 'chatFile')).toBeNull();
    expect(uploadProblem({ ...pdf, type: '' }, 'chatFile')).toBeNull();
    expect(uploadProblem({ ...pdf, name: 'virus.exe' }, 'chatFile')).toBe('FILE_TYPE_INVALID');
    expect(uploadProblem({ ...pdf, type: 'text/html' }, 'chatFile')).toBe('FILE_TYPE_INVALID');
    expect(uploadProblem({ ...pdf, name: 'list' }, 'chatFile')).toBe('FILE_TYPE_INVALID');
    expect(uploadProblem(pdf, 'photo')).toBe('FILE_TYPE_INVALID');
    expect(uploadProblem({ name: 'icon.svg', type: 'image/svg+xml', size: 1 }, 'chatMedia')).toBe('FILE_TYPE_INVALID');
  });

  it('limits the size', () => {
    expect(uploadProblem({ ...pdf, size: 0 }, 'chatFile')).toBe('FILE_EMPTY');
    expect(uploadProblem({ ...pdf, size: 10 * 1024 * 1024 }, 'chatFile')).toBeNull();
    expect(uploadProblem({ ...pdf, size: 10 * 1024 * 1024 + 1 }, 'chatFile')).toBe('FILE_TOO_LARGE');
  });

  it('restores a type that the system did not report', () => {
    expect(withKnownType(new File(['x'], 'list.DOCX')).type).toContain('wordprocessingml');
    expect(withKnownType(new File(['x'], 'list.pdf', { type: 'text/html' })).type).toBe('text/html');
    expect(withKnownType(new File(['x'], 'a.exe')).type).toBe('');
  });

  it('describes the rules to the picker and to the user', () => {
    expect(acceptOf('photo')).toBe('.jpg,image/jpeg,.jpeg,.png,image/png,.webp,image/webp');
    expect(formatNames('avatar')).toBe('JPG, PNG, WEBP');
    expect(maxMegabytes('avatar')).toBe(5);
    expect(formatFileSize(420 * 1024, 'en')).toBe('420 kB');
    expect(formatFileSize(1.4 * 1024 * 1024, 'uk')).toBe('1,4 МБ');
  });
});

describe('chat attachments (SRS 3.2.17)', () => {
  const MB = 1024 * 1024;
  const file = (name: string, type: string, size = MB) => ({ name, type, size });

  it('accepts photos, videos and documents up to 10 MB each', () => {
    const picked = pickFiles([file('a.jpg', 'image/jpeg'), file('b.webp', 'image/webp'), file('c.mp4', 'video/mp4', 10 * MB)], 0, 'chatMedia', 5);
    expect(picked.accepted.map((item) => item.name)).toEqual(['a.jpg', 'b.webp', 'c.mp4']);
    expect(picked.rejected).toEqual([]);
    expect(pickFiles([file('d.pdf', 'application/pdf'), file('e.txt', 'text/plain')], 0, 'chatFile', 5).accepted).toHaveLength(2);
  });

  it('refuses a file over 10 MB, an empty file and a forbidden type, one by one', () => {
    const picked = pickFiles(
      [file('big.jpg', 'image/jpeg', 10 * MB + 1), file('empty.png', 'image/png', 0), file('run.exe', 'application/x-msdownload'), file('ok.png', 'image/png')],
      0,
      'chatMedia',
      5
    );
    expect(picked.rejected).toEqual([
      { name: 'big.jpg', reason: 'FILE_TOO_LARGE' },
      { name: 'empty.png', reason: 'FILE_EMPTY' },
      { name: 'run.exe', reason: 'FILE_TYPE_INVALID' },
    ]);
    expect(picked.accepted.map((item) => item.name)).toEqual(['ok.png']);
  });

  it('does not let a photo in through the document picker or a document through the photo picker', () => {
    expect(pickFiles([file('a.jpg', 'image/jpeg')], 0, 'chatFile', 5).rejected[0].reason).toBe('FILE_TYPE_INVALID');
    expect(pickFiles([file('a.pdf', 'application/pdf')], 0, 'chatMedia', 5).rejected[0].reason).toBe('FILE_TYPE_INVALID');
  });

  it('keeps at most 5 attachments in a message, counting those already added', () => {
    const six = Array.from({ length: 6 }, (_, index) => file(`${index}.png`, 'image/png'));
    const fresh = pickFiles(six, 0, 'chatMedia', 5);
    expect(fresh.accepted).toHaveLength(5);
    expect(fresh.rejected).toEqual([{ name: '5.png', reason: 'TOO_MANY' }]);
    const later = pickFiles(six.slice(0, 3), 3, 'chatMedia', 5);
    expect(later.accepted.map((item) => item.name)).toEqual(['0.png', '1.png']);
    expect(later.rejected).toEqual([{ name: '2.png', reason: 'TOO_MANY' }]);
    // a rejected file does not take a place
    expect(pickFiles([file('x.exe', 'application/x-msdownload'), file('y.png', 'image/png')], 4, 'chatMedia', 5).accepted).toHaveLength(1);
  });
});

describe('downloadFile', () => {
  function environment(response: Partial<Response> | Error) {
    const link = { href: '', download: '', rel: '', click: vi.fn(), remove: vi.fn() };
    const deps = {
      fetch: vi.fn(async () => {
        if (response instanceof Error) throw response;
        return { ok: true, blob: async () => new Blob(['data']), ...response } as Response;
      }),
      document: { createElement: vi.fn(() => link), body: { appendChild: vi.fn() } } as unknown as Document,
      open: vi.fn(),
      createUrl: vi.fn(() => 'blob:local'),
      revokeUrl: vi.fn(),
    };
    return { link, deps };
  }

  it('saves the file under its own name', async () => {
    vi.useFakeTimers();
    const { link, deps } = environment({});
    await expect(downloadFile('https://cdn.example/f/abc', 'Довідка.pdf', deps)).resolves.toBe('saved');
    expect(deps.fetch).toHaveBeenCalledWith('https://cdn.example/f/abc', { credentials: 'omit' });
    expect(link).toMatchObject({ href: 'blob:local', download: 'Довідка.pdf' });
    expect(link.click).toHaveBeenCalled();
    expect(deps.open).not.toHaveBeenCalled();
    vi.runAllTimers();
    expect(deps.revokeUrl).toHaveBeenCalledWith('blob:local');
    vi.useRealTimers();
  });

  it('opens the link when the file cannot be fetched', async () => {
    const network = environment(new TypeError('Failed to fetch'));
    await expect(downloadFile('https://cdn.example/f/abc', 'a.pdf', network.deps)).resolves.toBe('opened');
    expect(network.deps.open).toHaveBeenCalledWith('https://cdn.example/f/abc');
    const expired = environment({ ok: false, status: 403 });
    await expect(downloadFile('https://cdn.example/f/old', 'a.pdf', expired.deps)).resolves.toBe('opened');
    expect(expired.link.click).not.toHaveBeenCalled();
  });
});
