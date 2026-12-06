import { OutgoingMail } from './mail.types';

export type MailLocale = 'uk' | 'en';

const escapeHtml = (value: string): string =>
  value
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');

function html(
  title: string,
  paragraphs: string[],
  button: { label: string; url: string },
): string {
  const body = paragraphs
    .map((p) => `<p style="margin:0 0 16px">${escapeHtml(p)}</p>`)
    .join('');
  return `<!doctype html><html><body style="margin:0;padding:24px;background:#EAE6D7;font-family:Arial,Helvetica,sans-serif;color:#1A2421">
<div style="max-width:520px;margin:0 auto;background:#ffffff;border-radius:12px;padding:32px">
<h1 style="margin:0 0 16px;font-size:22px;color:#4A5D23">${escapeHtml(title)}</h1>${body}
<p style="margin:24px 0"><a href="${escapeHtml(button.url)}" style="background:#4A5D23;color:#ffffff;text-decoration:none;padding:12px 20px;border-radius:8px;display:inline-block">${escapeHtml(button.label)}</a></p>
<p style="margin:0;font-size:13px;color:#5B7065;word-break:break-all">${escapeHtml(button.url)}</p>
</div></body></html>`;
}

/** SRS 3.2.1.4: e-mail with the activation link (valid for 24 hours). */
export function activationEmail(
  locale: MailLocale,
  firstName: string,
  url: string,
): Pick<OutgoingMail, 'subject' | 'text' | 'html'> {
  if (locale === 'en') {
    const lines = [
      `Hello, ${firstName}!`,
      'Thank you for registering on HelpRadar. To activate your account, open the link below. It is valid for 24 hours.',
      'If you did not create this account, simply ignore this e-mail.',
    ];
    return {
      subject: 'Activate your HelpRadar account',
      text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
      html: html('Activate your account', lines, {
        label: 'Activate account',
        url,
      }),
    };
  }
  const lines = [
    `Вітаємо, ${firstName}!`,
    'Дякуємо за реєстрацію на HelpRadar. Щоб активувати акаунт, відкрийте посилання нижче. Воно дійсне 24 години.',
    'Якщо ви не створювали акаунт, просто проігноруйте цей лист.',
  ];
  return {
    subject: 'Активація акаунта HelpRadar',
    text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
    html: html('Активація акаунта', lines, { label: 'Активувати акаунт', url }),
  };
}

/** SRS 3.2.5.3 step 5: reminder 24 hours before the announcement expires, with an "Extend" action. */
export function expiryReminderEmail(
  locale: MailLocale,
  firstName: string,
  title: string,
  url: string,
): Pick<OutgoingMail, 'subject' | 'text' | 'html'> {
  if (locale === 'en') {
    const lines = [
      `Hello, ${firstName}!`,
      `Your announcement "${title}" expires in 24 hours. If you still need help, extend it by up to 14 days.`,
    ];
    return {
      subject: `Your announcement "${title}" expires in 24 hours`,
      text: `${lines[0]}\n\n${lines[1]}\n${url}`,
      html: html('Your announcement expires soon', lines, {
        label: 'Extend',
        url,
      }),
    };
  }
  const lines = [
    `Вітаємо, ${firstName}!`,
    `Ваше оголошення «${title}» спливає через 24 години. Якщо допомога ще потрібна, продовжте його до 14 днів.`,
  ];
  return {
    subject: `Ваше оголошення «${title}» спливає через 24 години`,
    text: `${lines[0]}\n\n${lines[1]}\n${url}`,
    html: html('Оголошення скоро спливе', lines, { label: 'Продовжити', url }),
  };
}

/** SRS 3.2.12.3 step 5: confirmation link for a new e-mail address (valid for 24 hours). */
export function emailChangeEmail(
  locale: MailLocale,
  firstName: string,
  url: string,
): Pick<OutgoingMail, 'subject' | 'text' | 'html'> {
  if (locale === 'en') {
    const lines = [
      `Hello, ${firstName}!`,
      'You asked to use this address for your HelpRadar account. To confirm it, open the link below. It is valid for 24 hours.',
      'Until you confirm it, your previous address stays active. If you did not ask for this change, simply ignore this e-mail.',
    ];
    return {
      subject: 'Confirm your new HelpRadar e-mail',
      text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
      html: html('Confirm your new e-mail', lines, {
        label: 'Confirm e-mail',
        url,
      }),
    };
  }
  const lines = [
    `Вітаємо, ${firstName}!`,
    'Ви вказали цю адресу для свого акаунта HelpRadar. Щоб підтвердити її, відкрийте посилання нижче. Воно дійсне 24 години.',
    'Доки ви не підтвердите адресу, діє попередня. Якщо ви не змінювали e-mail, просто проігноруйте цей лист.',
  ];
  return {
    subject: 'Підтвердження нової адреси HelpRadar',
    text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
    html: html('Підтвердження нової адреси', lines, {
      label: 'Підтвердити e-mail',
      url,
    }),
  };
}

/** SRS 3.2.3.3 step 3: link for setting a new password (valid for 1 hour). */
export function passwordResetEmail(
  locale: MailLocale,
  firstName: string,
  url: string,
): Pick<OutgoingMail, 'subject' | 'text' | 'html'> {
  if (locale === 'en') {
    const lines = [
      `Hello, ${firstName}!`,
      'We received a request to reset the password of your HelpRadar account. To set a new password, open the link below. It is valid for 1 hour and can be used once.',
      'If you did not ask for this, simply ignore this e-mail - your password stays the same.',
    ];
    return {
      subject: 'Reset your HelpRadar password',
      text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
      html: html('Reset your password', lines, {
        label: 'Set a new password',
        url,
      }),
    };
  }
  const lines = [
    `Вітаємо, ${firstName}!`,
    'Ми отримали запит на відновлення пароля до вашого акаунта HelpRadar. Щоб задати новий пароль, відкрийте посилання нижче. Воно дійсне 1 годину і спрацьовує один раз.',
    'Якщо ви не робили цього запиту, просто проігноруйте лист - ваш пароль не зміниться.',
  ];
  return {
    subject: 'Відновлення пароля HelpRadar',
    text: `${lines[0]}\n\n${lines[1]}\n${url}\n\n${lines[2]}`,
    html: html('Відновлення пароля', lines, {
      label: 'Задати новий пароль',
      url,
    }),
  };
}

type MailContent = Pick<OutgoingMail, 'subject' | 'text' | 'html'>;

function notice(
  title: string,
  lines: string[],
  button: { label: string; url: string },
): MailContent {
  return {
    subject: title,
    text: `${lines.join('\n\n')}\n${button.url}`,
    html: html(title, lines, button),
  };
}

export type ModerationNoticeKind =
  'hide' | 'delete' | 'request_changes' | 'restore';

/** SRS 3.2.21.3 step 5: the author learns about the moderation decision and its reason. */
export function moderationNoticeEmail(
  locale: MailLocale,
  firstName: string,
  kind: ModerationNoticeKind,
  object: 'announcement' | 'gathering',
  title: string,
  reason: string | null,
  url: string,
): MailContent {
  const en = locale === 'en';
  const what = en
    ? object === 'gathering'
      ? 'gathering'
      : 'announcement'
    : object === 'gathering'
      ? 'збір'
      : 'оголошення';
  // "збір" is masculine, "оголошення" is neuter
  const your = object === 'gathering' ? 'ваш' : 'ваше';
  const Your = object === 'gathering' ? 'Ваш' : 'Ваше';
  const texts: Record<ModerationNoticeKind, [string, string]> = en
    ? {
        hide: [
          `Your ${what} was hidden`,
          `An administrator hid your ${what} "${title}". It is not visible to other users.`,
        ],
        delete: [
          `Your ${what} was removed`,
          `An administrator removed your ${what} "${title}".`,
        ],
        request_changes: [
          `Please update your ${what}`,
          `An administrator asks you to change your ${what} "${title}".`,
        ],
        restore: [
          `Your ${what} is visible again`,
          `An administrator restored your ${what} "${title}".`,
        ],
      }
    : {
        hide: [
          `${Your} ${what} приховано`,
          `Адміністратор приховав ${your} ${what} «${title}». Інші користувачі його не бачать.`,
        ],
        delete: [
          `${Your} ${what} видалено`,
          `Адміністратор видалив ${your} ${what} «${title}».`,
        ],
        request_changes: [
          `Будь ласка, змініть ${what}`,
          `Адміністратор просить вас змінити ${what} «${title}».`,
        ],
        restore: [
          `${Your} ${what} знову видно`,
          `Адміністратор відновив ${your} ${what} «${title}».`,
        ],
      };
  const [subject, line] = texts[kind];
  const lines = [en ? `Hello, ${firstName}!` : `Вітаємо, ${firstName}!`, line];
  if (reason) lines.push(en ? `Reason: ${reason}` : `Причина: ${reason}`);
  return notice(subject, lines, {
    label: en ? 'Open HelpRadar' : 'Відкрити HelpRadar',
    url,
  });
}

/** SRS 3.2.22.3: the user is told about the block, its end and the reason. */
export function accountBlockedEmail(
  locale: MailLocale,
  firstName: string,
  until: Date | null,
  reason: string,
  url: string,
): MailContent {
  if (locale === 'en') {
    const end = until
      ? `until ${until.toISOString().slice(0, 10)}`
      : 'permanently';
    return notice(
      'Your HelpRadar account is blocked',
      [
        `Hello, ${firstName}!`,
        `Your account is blocked ${end}.`,
        `Reason: ${reason}`,
      ],
      { label: 'Open HelpRadar', url },
    );
  }
  const end = until ? `до ${until.toISOString().slice(0, 10)}` : 'назавжди';
  return notice(
    'Ваш акаунт HelpRadar заблоковано',
    [
      `Вітаємо, ${firstName}!`,
      `Ваш акаунт заблоковано ${end}.`,
      `Причина: ${reason}`,
    ],
    { label: 'Відкрити HelpRadar', url },
  );
}

export function accountUnblockedEmail(
  locale: MailLocale,
  firstName: string,
  url: string,
): MailContent {
  return locale === 'en'
    ? notice(
        'Your HelpRadar account is unblocked',
        [
          `Hello, ${firstName}!`,
          'An administrator unblocked your account. You can log in again.',
        ],
        { label: 'Log in', url },
      )
    : notice(
        'Ваш акаунт HelpRadar розблоковано',
        [
          `Вітаємо, ${firstName}!`,
          'Адміністратор розблокував ваш акаунт. Ви знову можете увійти.',
        ],
        { label: 'Увійти', url },
      );
}

export function accountDeletedEmail(
  locale: MailLocale,
  firstName: string,
  reason: string,
  url: string,
): MailContent {
  return locale === 'en'
    ? notice(
        'Your HelpRadar account was deleted',
        [
          `Hello, ${firstName}!`,
          'An administrator deleted your account and its personal data.',
          `Reason: ${reason}`,
        ],
        { label: 'Open HelpRadar', url },
      )
    : notice(
        'Ваш акаунт HelpRadar видалено',
        [
          `Вітаємо, ${firstName}!`,
          'Адміністратор видалив ваш акаунт і персональні дані.',
          `Причина: ${reason}`,
        ],
        { label: 'Відкрити HelpRadar', url },
      );
}
