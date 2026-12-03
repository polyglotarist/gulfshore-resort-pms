import { addDays, isoDate, nights } from './dates';

describe('dates', () => {
  it('formats the local calendar day, not the UTC one', () => {
    expect(isoDate(new Date(2026, 11, 31, 23, 30))).toBe('2026-12-31');
    expect(isoDate(new Date(2027, 0, 5))).toBe('2027-01-05');
  });

  it('counts nights across a month end and a daylight-saving change', () => {
    expect(nights(new Date(2026, 11, 30), new Date(2027, 0, 2))).toBe(3);
    expect(nights(new Date(2027, 2, 13), new Date(2027, 2, 15))).toBe(2);
  });

  it('adds days from midnight', () => {
    expect(isoDate(addDays(new Date(2026, 1, 28, 15), 1))).toBe('2026-03-01');
  });
});
