import {
  accountStatusTemplate,
  announcementExpiringTemplate,
  chatOfflineMessageEmail,
  complaintResolvedTemplate,
  gatheringExpiringTemplate,
  helpAcceptedTemplate,
  helpCancelledTemplate,
  helpCompletedTemplate,
  helpDeclinedTemplate,
  helpWithdrawnTemplate,
  moderationDecisionTemplate,
  newResponseTemplate,
  reviewReceivedTemplate,
} from './notifications.templates';

describe('notification templates (uk & en)', () => {
  const templates = [
    newResponseTemplate({
      actorName: 'Марія',
      title: 'Продукти',
      kind: 'request_response',
      link: '/main/announcement/1',
    }),
    newResponseTemplate({
      actorName: 'Марія',
      title: 'Доставка',
      kind: 'offer_request',
      link: '/my-help',
    }),
    helpAcceptedTemplate({
      actorName: 'Олег',
      title: 'Ліки',
      link: '/main/announcement/2',
    }),
    helpDeclinedTemplate({
      title: 'Ліки',
      reason: 'another_chosen',
      link: '/my-help',
    }),
    helpWithdrawnTemplate({
      actorName: 'Іван',
      title: 'Транспорт',
      link: '/my-help',
    }),
    helpCancelledTemplate({
      actorName: 'Іван',
      title: 'Транспорт',
      selfAction: false,
      link: '/my-help',
    }),
    helpCompletedTemplate({
      actorName: 'Анна',
      title: 'Вода',
      link: '/my-help',
    }),
    reviewReceivedTemplate({
      authorName: 'Анна',
      rating: 5,
      comment: '<script>alert(1)</script> Дякую!',
      title: 'Вода',
      link: '/profile',
    }),
    announcementExpiringTemplate({
      title: 'Допомога',
      link: '/my-announcements',
    }),
    gatheringExpiringTemplate({
      title: 'Генератор',
      link: '/gatherings/3',
    }),
    moderationDecisionTemplate({
      decision: 'request_changes',
      object: 'gathering',
      title: 'Збір на тепло',
      reason: 'Уточніть опис',
      link: '/gatherings/3',
    }),
    complaintResolvedTemplate({
      targetLabel: 'Пост',
      outcome: 'Resolved',
      link: '/main',
    }),
    accountStatusTemplate({ kind: 'unblocked' }),
  ];

  it('produces valid bilingual in-app and escaped HTML emails for every template', () => {
    for (const tpl of templates) {
      expect(tpl.inApp.titleUk.length).toBeGreaterThan(0);
      expect(tpl.inApp.titleEn.length).toBeGreaterThan(0);
      expect(tpl.inApp.bodyUk.length).toBeGreaterThan(0);
      expect(tpl.inApp.bodyEn.length).toBeGreaterThan(0);

      for (const locale of ['uk', 'en'] as const) {
        const mail = tpl.email(locale, 'Артем', 'https://helpradar.test');
        expect(mail.subject.length).toBeGreaterThan(0);
        expect(mail.text).toContain('https://helpradar.test');
        expect(mail.html).toContain('<!doctype html>');
        expect(mail.html).toContain('href="https://helpradar.test');
        expect(mail.html?.match(/https:\/\/helpradar\.test/g)).toHaveLength(1);
        expect(mail.html).not.toContain('<script>');
      }
    }
  });

  it('renders offline chat message email in both locales', () => {
    const uk = chatOfflineMessageEmail(
      'uk',
      'Артем',
      'Олена',
      'Привіт, коли зручно?',
      'https://helpradar.test/chat',
    );
    const en = chatOfflineMessageEmail(
      'en',
      'Artem',
      'Olena',
      '<b>Hello</b>',
      'https://helpradar.test/chat',
    );
    expect(uk.subject).toContain('Олена');
    expect(en.html).toContain('&lt;b&gt;Hello&lt;/b&gt;');
  });
});
