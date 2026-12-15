import { resetsIn } from './demo-info';

describe('resetsIn', () => {
  const now = Date.parse('2026-12-14T12:00:00Z');

  it('says soon when the reset is minutes away or overdue', () => {
    expect(resetsIn('2026-12-14T12:03:00Z', now)).toBe('soon');
    expect(resetsIn('2026-12-14T11:00:00Z', now)).toBe('soon');
  });

  it('counts minutes up to an hour and a half, hours after that', () => {
    expect(resetsIn('2026-12-14T12:40:00Z', now)).toBe('in 40 minutes');
    expect(resetsIn('2026-12-14T17:10:00Z', now)).toBe('in 5 hours');
  });
});
