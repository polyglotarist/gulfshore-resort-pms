import { endsNextDay, shiftHours, shiftLabel, weekStart } from './shifts';
import { shift } from '../../testing/staff';

describe('shift rules', () => {
  it('works out hours like the API, overnight shifts included', () => {
    expect(shiftHours('07:00', '15:00')).toBe(8);
    expect(shiftHours('23:00:00', '07:00:00')).toBe(8);
    expect(shiftHours('15:30', '23:45')).toBe(8.25);
    expect(endsNextDay('23:00', '07:00')).toBe(true);
    expect(endsNextDay('07:00', '15:00')).toBe(false);
  });

  it('labels a night shift with +1', () => {
    expect(shiftLabel(shift(1, 1, '2026-12-07', { startTime: '23:00:00', endTime: '07:00:00', endsNextDay: true }))).toBe('23:00–07:00 (+1)');
  });

  it('weeks start on Monday', () => {
    // Sat Dec 5 2026 -> Mon Nov 30; a Monday stays itself
    expect(weekStart(new Date(2026, 11, 5))).toEqual(new Date(2026, 10, 30));
    expect(weekStart(new Date(2026, 11, 7, 18))).toEqual(new Date(2026, 11, 7));
  });
});
