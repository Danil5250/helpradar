import type { MailLocale } from '../email/mail.templates';
import type { OutgoingMail } from '../email/mail.types';

export interface InAppPayload {
  titleUk: string;
  titleEn: string;
  bodyUk: string;
  bodyEn: string;
  link?: string | null;
}

export type EmailBuilder = (
  locale: MailLocale,
  firstName: string,
  appUrl: string,
) => Pick<OutgoingMail, 'subject' | 'text' | 'html'>;

export interface NotificationTemplate {
  inApp: InAppPayload;
  email: EmailBuilder;
}

type MailContent = Pick<OutgoingMail, 'subject' | 'text' | 'html'>;

const clip = (value: string, max: number): string =>
  value.length > max ? `${value.slice(0, max - 1)}…` : value;

const escapeHtml = (value: string): string =>
  value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');

function renderEmail(
  title: string,
  paragraphs: string[],
  button: { label: string; url: string },
): MailContent {
  const body = paragraphs
    .map((p) => `<p style="margin:0 0 16px">${escapeHtml(p)}</p>`)
    .join('');
  return {
    subject: title,
    text: `${paragraphs.join('\n\n')}\n${button.url}`,
    html: `<!doctype html><html><body style="margin:0;padding:24px;background:#EAE6D7;font-family:Arial,Helvetica,sans-serif;color:#1A2421">
<div style="max-width:520px;margin:0 auto;background:#ffffff;border-radius:12px;padding:32px">
<h1 style="margin:0 0 16px;font-size:22px;color:#4A5D23">${escapeHtml(title)}</h1>${body}
<p style="margin:24px 0"><a href="${escapeHtml(button.url)}" style="background:#4A5D23;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;display:inline-block">${escapeHtml(button.label)}</a></p>
<p style="margin:0;font-size:13px;color:#5B7065;word-break:break-all">${escapeHtml(button.url)}</p>
</div></body></html>`,
  };
}

function buildUrl(appUrl: string, path: string): string {
  const base = appUrl.replace(/\/+$/, '');
  if (!path) return base;
  return `${base}${path.startsWith('/') ? path : `/${path}`}`;
}

function template(
  inApp: InAppPayload,
  build: (locale: MailLocale, firstName: string, url: string) => MailContent,
): NotificationTemplate {
  const link = inApp.link ?? null;
  return {
    inApp: {
      titleUk: clip(inApp.titleUk, 200),
      titleEn: clip(inApp.titleEn, 200),
      bodyUk: clip(inApp.bodyUk, 1000),
      bodyEn: clip(inApp.bodyEn, 1000),
      link: link ? clip(link, 255) : null,
    },
    email: (locale, firstName, appUrl) =>
      build(locale, firstName, buildUrl(appUrl, link ?? '')),
  };
}

/** SRS 3.2.10: volunteer responded to a HelpRequest or PersonInNeed requested help on a HelpOffer. */
export function newResponseTemplate(params: {
  actorName: string;
  title: string;
  kind: 'request_response' | 'offer_request';
  link: string;
}): NotificationTemplate {
  const isOffer = params.kind === 'offer_request';
  const titleUk = isOffer
    ? 'Новий запит на вашу пропозицію'
    : 'Новий відгук на вашу заявку';
  const titleEn = isOffer
    ? 'New request for your help offer'
    : 'New response to your help request';
  const bodyUk = isOffer
    ? `${params.actorName} звернувся(-лася) по допомогу за пропозицією «${params.title}».`
    : `${params.actorName} відгукнувся(-лася) на вашу заявку «${params.title}».`;
  const bodyEn = isOffer
    ? `${params.actorName} requested help for your offer "${params.title}".`
    : `${params.actorName} responded to your help request "${params.title}".`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
          en
            ? 'Open HelpRadar to review the details and continue in chat.'
            : 'Відкрийте HelpRadar, щоб переглянути деталі та продовжити спілкування в чаті.',
        ],
        { label: en ? 'Open HelpRadar' : 'Переглянути в HelpRadar', url },
      );
    },
  );
}

/** SRS 3.2.11: volunteer confirmed (or direct offer accepted); exact address & contact unlocked. */
export function helpAcceptedTemplate(params: {
  actorName: string;
  title: string;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Допомогу підтверджено';
  const titleEn = 'Help confirmed';
  const bodyUk = `${params.actorName} підтвердив(-ла) вашу участь у «${params.title}». Точна адреса та контакти тепер доступні в оголошенні та чаті.`;
  const bodyEn = `${params.actorName} confirmed your participation in "${params.title}". Exact address and contacts are now available in the announcement and chat.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open announcement' : 'Відкрити оголошення', url },
      );
    },
  );
}

/** SRS 3.2.11: response declined or another volunteer was confirmed. */
export function helpDeclinedTemplate(params: {
  title: string;
  reason: 'declined' | 'another_chosen';
  link: string;
}): NotificationTemplate {
  const another = params.reason === 'another_chosen';
  const titleUk = another ? 'Обрано іншого волонтера' : 'Відгук відхилено';
  const titleEn = another
    ? 'Another volunteer was chosen'
    : 'Response declined';
  const bodyUk = another
    ? `За заявкою «${params.title}» підтверджено іншого волонтера. Дякуємо за готовність допомогти!`
    : `Ваш відгук на «${params.title}» відхилено.`;
  const bodyEn = another
    ? `Another volunteer was confirmed for "${params.title}". Thank you for offering to help!`
    : `Your response to "${params.title}" was declined.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open My Help' : 'Відкрити «Моя допомога»', url },
      );
    },
  );
}

/** SRS 3.2.11: initiator withdrew a pending response. */
export function helpWithdrawnTemplate(params: {
  actorName: string;
  title: string;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Відгук відкликано';
  const titleEn = 'Response withdrawn';
  const bodyUk = `${params.actorName} відкликав(-ла) свій відгук на «${params.title}».`;
  const bodyEn = `${params.actorName} withdrew their response to "${params.title}".`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open My Help' : 'Відкрити «Моя допомога»', url },
      );
    },
  );
}

/** SRS 3.2.11.3 step 4: InProgress assignment cancelled; exact location & contact access revoked. */
export function helpCancelledTemplate(params: {
  actorName: string;
  title: string;
  selfAction: boolean;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Виконання допомоги скасовано';
  const titleEn = 'Help assignment cancelled';
  const bodyUk = params.selfAction
    ? `Ви скасували домовленість щодо «${params.title}». Доступ до точної адреси та контактів відкликано.`
    : `${params.actorName} скасував(-ла) домовленість щодо «${params.title}». Доступ до точної адреси та контактів відкликано.`;
  const bodyEn = params.selfAction
    ? `You cancelled the assignment for "${params.title}". Access to exact address and contacts has been revoked.`
    : `${params.actorName} cancelled the assignment for "${params.title}". Access to exact address and contacts has been revoked.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open My Help' : 'Відкрити «Моя допомога»', url },
      );
    },
  );
}

/** SRS 3.2.11.3 step 5: requester marked help as completed. */
export function helpCompletedTemplate(params: {
  actorName: string;
  title: string;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Допомогу завершено';
  const titleEn = 'Help completed';
  const bodyUk = `${params.actorName} позначив(-ла) «${params.title}» як виконане. Дякуємо за вашу допомогу!`;
  const bodyEn = `${params.actorName} marked "${params.title}" as completed. Thank you for your help!`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open My Help' : 'Відкрити «Моя допомога»', url },
      );
    },
  );
}

/** SRS 3.2.14.3 step 6: volunteer receives a notification when a review is submitted. */
export function reviewReceivedTemplate(params: {
  authorName: string;
  rating: number;
  comment: string;
  title: string;
  link: string;
}): NotificationTemplate {
  const trimmedComment = params.comment.trim();
  const snippet = trimmedComment ? clip(trimmedComment, 200) : '';
  const titleUk = `Новий відгук: ${params.rating}/5 ★`;
  const titleEn = `New review: ${params.rating}/5 ★`;
  const bodyUk = snippet
    ? `${params.authorName} оцінив(-ла) вашу допомогу за «${params.title}» на ${params.rating} з 5: «${snippet}».`
    : `${params.authorName} оцінив(-ла) вашу допомогу за «${params.title}» на ${params.rating} з 5.`;
  const bodyEn = snippet
    ? `${params.authorName} rated your help on "${params.title}" ${params.rating} out of 5: "${snippet}".`
    : `${params.authorName} rated your help on "${params.title}" ${params.rating} out of 5.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'View profile' : 'Переглянути профіль', url },
      );
    },
  );
}

/** SRS 3.2.5.3 step 5: reminder 24 hours before an announcement expires. */
export function announcementExpiringTemplate(params: {
  title: string;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Оголошення скоро спливе';
  const titleEn = 'Your announcement expires soon';
  const bodyUk = `Ваше оголошення «${params.title}» спливає через 24 години. Якщо допомога ще потрібна, продовжте його до 14 днів.`;
  const bodyEn = `Your announcement "${params.title}" expires in 24 hours. If you still need help, extend it by up to 14 days.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en
          ? `Your announcement "${params.title}" expires in 24 hours`
          : `Ваше оголошення «${params.title}» спливає через 24 години`,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Extend' : 'Продовжити', url },
      );
    },
  );
}

/** Reminder 24 hours before a fundraising gathering expires. */
export function gatheringExpiringTemplate(params: {
  title: string;
  link: string;
}): NotificationTemplate {
  const titleUk = 'Збір скоро завершиться';
  const titleEn = 'Your gathering expires soon';
  const bodyUk = `Ваш збір «${params.title}» завершиться протягом 24 годин. За потреби ви можете продовжити його до 14 днів.`;
  const bodyEn = `Your gathering "${params.title}" ends within 24 hours. You can extend it by up to 14 days if needed.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en
          ? `Your gathering "${params.title}" ends soon`
          : `Ваш збір «${params.title}» скоро завершиться`,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open gathering' : 'Відкрити збір', url },
      );
    },
  );
}

export type ModerationObjectKind =
  'announcement' | 'gathering' | 'comment' | 'message';
export type ModerationDecisionKind =
  'approve' | 'hide' | 'delete' | 'request_changes' | 'restore';

/** SRS 3.2.21.3 step 6: notify author about moderation decisions across all content types. */
export function moderationDecisionTemplate(params: {
  decision: ModerationDecisionKind;
  object: ModerationObjectKind;
  title: string;
  reason: string | null;
  link: string;
}): NotificationTemplate {
  const whatUk: Record<ModerationObjectKind, [string, string, string]> = {
    announcement: ['оголошення', 'ваше', 'Ваше'],
    gathering: ['збір', 'ваш', 'Ваш'],
    comment: ['відгук', 'ваш', 'Ваш'],
    message: ['повідомлення в чаті', 'ваше', 'Ваше'],
  };
  const whatEn: Record<ModerationObjectKind, string> = {
    announcement: 'announcement',
    gathering: 'gathering',
    comment: 'review',
    message: 'chat message',
  };
  const [nounUk, yourUk, YourUk] = whatUk[params.object];
  const nounEn = whatEn[params.object];
  const label = clip(params.title || nounUk, 120);
  const labelEn = clip(params.title || nounEn, 120);

  const ukCopy: Record<ModerationDecisionKind, [string, string]> = {
    approve: [
      `${YourUk} ${nounUk} схвалено модерацією`,
      `Адміністратор перевірив ${yourUk} ${nounUk} «${label}» і не виявив порушень.`,
    ],
    hide: [
      `${YourUk} ${nounUk} приховано`,
      `Адміністратор приховав ${yourUk} ${nounUk} «${label}». Інші користувачі його не бачать.`,
    ],
    delete: [
      `${YourUk} ${nounUk} видалено`,
      `Адміністратор видалив ${yourUk} ${nounUk} «${label}».`,
    ],
    request_changes: [
      `Будь ласка, змініть ${nounUk}`,
      `Адміністратор просить вас змінити ${nounUk} «${label}».`,
    ],
    restore: [
      `${YourUk} ${nounUk} відновлено`,
      `Адміністратор відновив ${yourUk} ${nounUk} «${label}».`,
    ],
  };

  const enCopy: Record<ModerationDecisionKind, [string, string]> = {
    approve: [
      `Your ${nounEn} was approved`,
      `An administrator reviewed your ${nounEn} "${labelEn}" and found no violations.`,
    ],
    hide: [
      `Your ${nounEn} was hidden`,
      `An administrator hid your ${nounEn} "${labelEn}". It is not visible to other users.`,
    ],
    delete: [
      `Your ${nounEn} was removed`,
      `An administrator removed your ${nounEn} "${labelEn}".`,
    ],
    request_changes: [
      `Please update your ${nounEn}`,
      `An administrator asks you to change your ${nounEn} "${labelEn}".`,
    ],
    restore: [
      `Your ${nounEn} is visible again`,
      `An administrator restored your ${nounEn} "${labelEn}".`,
    ],
  };

  const [titleUk, baseUk] = ukCopy[params.decision];
  const [titleEn, baseEn] = enCopy[params.decision];
  const bodyUk = params.reason ? `${baseUk} Причина: ${params.reason}` : baseUk;
  const bodyEn = params.reason ? `${baseEn} Reason: ${params.reason}` : baseEn;

  return template(
    {
      titleUk,
      titleEn,
      bodyUk,
      bodyEn,
      link: params.decision === 'delete' ? '/main' : params.link,
    },
    (locale, firstName, url) => {
      const en = locale === 'en';
      const lines = [
        en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
        en ? baseEn : baseUk,
      ];
      if (params.reason) {
        lines.push(
          en ? `Reason: ${params.reason}` : `Причина: ${params.reason}`,
        );
      }
      return renderEmail(en ? titleEn : titleUk, lines, {
        label: en ? 'Open HelpRadar' : 'Відкрити HelpRadar',
        url,
      });
    },
  );
}

/** SRS 3.2.21 / Figure 4.7: notify the reporter when their complaint has been processed. */
export function complaintResolvedTemplate(params: {
  targetLabel: string;
  outcome: 'Resolved' | 'Rejected';
  link?: string;
}): NotificationTemplate {
  const resolved = params.outcome === 'Resolved';
  const label = clip(params.targetLabel || 'HelpRadar', 120);
  const titleUk = 'Вашу скаргу розглянуто';
  const titleEn = 'Your complaint has been reviewed';
  const bodyUk = resolved
    ? `Адміністратор розглянув вашу скаргу щодо «${label}» і вжив заходів. Дякуємо за допомогу спільноті!`
    : `Адміністратор розглянув вашу скаргу щодо «${label}» і не виявив порушень правил.`;
  const bodyEn = resolved
    ? `An administrator reviewed your report about "${label}" and took action. Thank you for helping keep the community safe!`
    : `An administrator reviewed your report about "${label}" and found no rule violations.`;

  return template(
    { titleUk, titleEn, bodyUk, bodyEn, link: params.link ?? '/main' },
    (locale, firstName, url) => {
      const en = locale === 'en';
      return renderEmail(
        en ? titleEn : titleUk,
        [
          en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
          en ? bodyEn : bodyUk,
        ],
        { label: en ? 'Open HelpRadar' : 'Відкрити HelpRadar', url },
      );
    },
  );
}

/** In-app account status notification (unblocked, admin role granted/revoked). */
export function accountStatusTemplate(params: {
  kind: 'unblocked' | 'admin_granted' | 'admin_revoked';
}): NotificationTemplate {
  const copy = {
    unblocked: {
      titleUk: 'Ваш акаунт розблоковано',
      titleEn: 'Your account is unblocked',
      bodyUk:
        'Адміністратор розблокував ваш акаунт. Усі функції знову доступні.',
      bodyEn:
        'An administrator unblocked your account. All features are available again.',
      link: '/profile',
    },
    admin_granted: {
      titleUk: 'Вам надано права адміністратора',
      titleEn: 'Administrator access granted',
      bodyUk:
        'Вам призначено роль адміністратора. Щоб відкрити адмін-панель, налаштуйте двофакторну автентифікацію.',
      bodyEn:
        'You have been granted administrator privileges. Set up two-factor authentication to open the admin panel.',
      link: '/admin/verify',
    },
    admin_revoked: {
      titleUk: 'Права адміністратора відкликано',
      titleEn: 'Administrator access revoked',
      bodyUk:
        'Вашу роль адміністратора відкликано. Обліковий запис повернуто до звичайної ролі.',
      bodyEn:
        'Your administrator privileges were revoked. Your account has returned to its regular role.',
      link: '/profile',
    },
  }[params.kind];

  return template(copy, (locale, firstName, url) => {
    const en = locale === 'en';
    return renderEmail(
      en ? copy.titleEn : copy.titleUk,
      [
        en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
        en ? copy.bodyEn : copy.bodyUk,
      ],
      { label: en ? 'Open HelpRadar' : 'Відкрити HelpRadar', url },
    );
  });
}

/** SRS 3.2.16.3 step 6: offline > 15 min chat message e-mail notification. */
export function chatOfflineMessageEmail(
  locale: MailLocale,
  firstName: string,
  senderName: string,
  preview: string,
  url: string,
): MailContent {
  const en = locale === 'en';
  const snippet = clip(preview.trim(), 240);
  const title = en
    ? `New message from ${senderName}`
    : `Нове повідомлення від ${senderName}`;
  const lines = [
    en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`,
    en
      ? `You have an unread message from ${senderName} on HelpRadar.`
      : `У вас є непрочитане повідомлення від ${senderName} на HelpRadar.`,
  ];
  if (snippet) {
    lines.push(en ? `"${snippet}"` : `«${snippet}»`);
  }
  return renderEmail(title, lines, {
    label: en ? 'Open chat' : 'Відкрити чат',
    url,
  });
}
