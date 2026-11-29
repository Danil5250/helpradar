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
