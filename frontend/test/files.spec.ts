import { describe, expect, it } from 'vitest';
import { acceptOf, formatFileSize, formatNames, maxMegabytes, uploadProblem, withKnownType } from '../utils/files';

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
