import { describe, expect, it } from 'vitest';
import { attachmentView, chatTime, initials, latestFirst, messageView, safeUrl } from '../utils/chat';

describe('chat', () => {
  it('lets only web links through', () => {
    expect(safeUrl('https://cdn.test/a.png')).toBe('https://cdn.test/a.png');
    for (const url of ['javascript:alert(1)', 'data:text/html,x', 'http://cdn.test/a', 'a.png', '', null]) expect(safeUrl(url)).toBe('');
    expect(attachmentView({ type: 'file', asset_url: 'javascript:alert(1)' })).toBeNull();
    expect(attachmentView({ type: 'call' })).toBeNull();
  });

  it('describes attachments', () => {
    expect(attachmentView({ type: 'image', image_url: 'https://cdn.test/a.jpg', title: 'a.jpg', file_size: 5, exif_removed: true })).toMatchObject({
      kind: 'image',
      name: 'a.jpg',
      size: 5,
      cleaned: true,
    });
    expect(attachmentView({ type: 'unknown', asset_url: 'https://cdn.test/a' })?.kind).toBe('file');
  });

  it('formats names and times', () => {
    const now = new Date(2026, 10, 29, 12, 0);
    expect(initials('Марія К.')).toBe('МК');
    expect(chatTime(new Date(2026, 10, 29, 10, 21).toISOString(), 'uk', now)).toBe('10:21');
    expect(chatTime(new Date(2026, 10, 28, 18, 2).toISOString(), 'uk', now)).toBe('Учора, 18:02');
    expect(chatTime(new Date(2026, 10, 20, 18, 2).toISOString(), 'uk', now)).toBe('20.11.2026');
  });

  it('puts the latest dialogue first', () => {
    const list = [{ updatedAt: null }, { updatedAt: '2026-11-28T10:00:00Z' }, { updatedAt: '2026-11-29T10:00:00Z' }];
    expect([...list].sort(latestFirst).map((item) => item.updatedAt)).toEqual(['2026-11-29T10:00:00Z', '2026-11-28T10:00:00Z', null]);
  });

  it('marks own, read and deleted messages', () => {
    const at = new Date('2026-11-29T10:00:00Z');
    const raw: any = {
      id: '1',
      text: 'Hi',
      type: 'regular',
      user: { id: 'user-1' },
      created_at: at,
      reaction_counts: { like: 2, other: 1 },
      own_reactions: [],
    };
    expect(messageView(raw, 'user-1', at)).toMatchObject({ mine: true, read: true, reactions: [{ type: 'like', count: 2, mine: false }] });
    expect(messageView(raw, 'user-2', null)).toMatchObject({ mine: false, read: false });
    expect(messageView({ ...raw, type: 'deleted' }, 'user-1', null).deleted).toBe(true);
  });
});
