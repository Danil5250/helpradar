/** The only place that lists what may be uploaded to the site: pickers, hints and validation all read it. */
export interface FileFormat {
  extension: string;
  types: readonly string[];
}

export type UploadKind = 'photo' | 'avatar' | 'chatMedia' | 'chatFile';

export interface UploadRule {
  formats: readonly FileFormat[];
  maxBytes: number;
}

const MB = 1024 * 1024;
const JPEG: FileFormat = { extension: 'jpg', types: ['image/jpeg'] };
const JPEG_LONG: FileFormat = { extension: 'jpeg', types: ['image/jpeg'] };
const PNG: FileFormat = { extension: 'png', types: ['image/png'] };
const WEBP: FileFormat = { extension: 'webp', types: ['image/webp'] };
const IMAGES = [JPEG, JPEG_LONG, PNG, WEBP] as const;

export const UPLOAD_RULES: Record<UploadKind, UploadRule> = {
  photo: { formats: IMAGES, maxBytes: 10 * MB },
  avatar: { formats: IMAGES, maxBytes: 5 * MB },
  chatMedia: {
    formats: [...IMAGES, { extension: 'mp4', types: ['video/mp4'] }, { extension: 'webm', types: ['video/webm'] }],
    maxBytes: 10 * MB,
  },
  chatFile: {
    formats: [
      { extension: 'pdf', types: ['application/pdf'] },
      { extension: 'doc', types: ['application/msword'] },
      { extension: 'docx', types: ['application/vnd.openxmlformats-officedocument.wordprocessingml.document'] },
      { extension: 'xls', types: ['application/vnd.ms-excel'] },
      { extension: 'xlsx', types: ['application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'] },
      { extension: 'txt', types: ['text/plain'] },
      { extension: 'mp3', types: ['audio/mpeg', 'audio/mp3'] },
    ],
    maxBytes: 10 * MB,
  },
};

export type UploadProblem = 'FILE_TYPE_INVALID' | 'FILE_TOO_LARGE' | 'FILE_EMPTY';

function extensionOf(name: string): string {
  const dot = name.lastIndexOf('.');
  return dot < 0 ? '' : name.slice(dot + 1).toLowerCase();
}

/** Both the extension and the type must be allowed; some systems report no type for office documents. */
export function uploadProblem(file: { name: string; type: string; size: number }, kind: UploadKind): UploadProblem | null {
  const rule = UPLOAD_RULES[kind];
  const format = rule.formats.find((item) => item.extension === extensionOf(file.name));
  if (!format || (file.type !== '' && !format.types.includes(file.type))) return 'FILE_TYPE_INVALID';
  if (file.size <= 0) return 'FILE_EMPTY';
  return file.size > rule.maxBytes ? 'FILE_TOO_LARGE' : null;
}

/** Some systems report no type for office documents, and the server refuses a file without one. */
export function withKnownType(file: File): File {
  if (file.type) return file;
  const formats = Object.values(UPLOAD_RULES).flatMap((rule) => rule.formats);
  const type = formats.find((format) => format.extension === extensionOf(file.name))?.types[0];
  return type ? new File([file], file.name, { type }) : file;
}

/** Value of the `accept` attribute: extensions and types, because pickers differ in which of them they respect. */
export function acceptOf(kind: UploadKind): string {
  const { formats } = UPLOAD_RULES[kind];
  return [...new Set(formats.flatMap((format) => [`.${format.extension}`, ...format.types]))].join(',');
}

/** "JPG, PNG, WEBP": the long JPEG spelling is accepted but not repeated to the user. */
export function formatNames(kind: UploadKind): string {
  return UPLOAD_RULES[kind].formats
    .filter((format) => format !== JPEG_LONG)
    .map((format) => format.extension.toUpperCase())
    .join(', ');
}

export const maxMegabytes = (kind: UploadKind): number => UPLOAD_RULES[kind].maxBytes / MB;

export function formatFileSize(bytes: number, locale = 'en'): string {
  const unit = bytes < 1024 ? 'byte' : bytes < MB ? 'kilobyte' : 'megabyte';
  const value = unit === 'byte' ? bytes : bytes / (unit === 'kilobyte' ? 1024 : MB);
  return new Intl.NumberFormat(locale, { style: 'unit', unit, unitDisplay: 'short', maximumFractionDigits: unit === 'megabyte' ? 1 : 0 }).format(value);
}

export type RejectReason = UploadProblem | 'TOO_MANY';

export interface PickedFiles<T> {
  accepted: T[];
  rejected: Array<{ name: string; reason: RejectReason }>;
}

/**
 * SRS 3.2.17: which of the picked files join a message that already has `attached` files. Every file is
 * checked on its own, so one bad file does not stop the others, and the limit counts the accepted ones.
 */
export function pickFiles<T extends { name: string; type: string; size: number }>(
  files: readonly T[],
  attached: number,
  kind: UploadKind,
  limit: number
): PickedFiles<T> {
  const result: PickedFiles<T> = { accepted: [], rejected: [] };
  for (const file of files) {
    const problem = uploadProblem(file, kind);
    if (problem) result.rejected.push({ name: file.name, reason: problem });
    else if (attached + result.accepted.length >= limit) result.rejected.push({ name: file.name, reason: 'TOO_MANY' });
    else result.accepted.push(file);
  }
  return result;
}

/**
 * Saves a file under its own name. Files of the chat live on another domain, where browsers ignore the
 * `download` attribute and open the file instead, so it is fetched first; without access the link opens.
 */
export async function downloadFile(
  url: string,
  name: string,
  deps: { fetch: typeof fetch; document: Document; open: (url: string) => void; createUrl: (blob: Blob) => string; revokeUrl: (url: string) => void } = {
    fetch: globalThis.fetch.bind(globalThis),
    document: globalThis.document,
    open: (target) => globalThis.open(target, '_blank', 'noopener'),
    createUrl: (blob) => URL.createObjectURL(blob),
    revokeUrl: (target) => URL.revokeObjectURL(target),
  }
): Promise<'saved' | 'opened'> {
  try {
    const response = await deps.fetch(url, { credentials: 'omit' });
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const local = deps.createUrl(await response.blob());
    const link = deps.document.createElement('a');
    link.href = local;
    link.download = name;
    link.rel = 'noopener';
    deps.document.body.appendChild(link);
    link.click();
    link.remove();
    // the browser has taken the file; the copy in memory can go a little later
    setTimeout(() => deps.revokeUrl(local), 10_000);
    return 'saved';
  } catch {
    deps.open(url);
    return 'opened';
  }
}
