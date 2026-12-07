import { MenuItem } from '../core/api/models';
import { SEATINGS, basketLines, basketTotal, byCategory, minutesSince, reservedAt } from './dining-logic';
import { taxOn } from '../shared/tax';

const item = (id: number, category: MenuItem['category'], price: number): MenuItem => ({ id, name: `Item ${id}`, category, price });

describe('dining logic', () => {
  it('groups the menu by course in menu order and skips empty courses', () => {
    const groups = byCategory([item(1, 'DRINK', 4), item(2, 'MAIN', 24), item(3, 'MAIN', 31)]);
    expect(groups.map((g) => g.label)).toEqual(['Mains', 'Drinks']);
    expect(groups[0].items.map((i) => i.id)).toEqual([2, 3]);
  });

  it('adds the basket in cents so 0.1 + 0.2 stays 0.30', () => {
    expect(basketTotal([item(1, 'DRINK', 0.1), item(2, 'DRINK', 0.2)], { 1: 1, 2: 1 })).toBe(0.3);
    expect(basketTotal([item(1, 'MAIN', 24.5)], { 1: 3 })).toBe(73.5);
    expect(basketTotal([item(1, 'MAIN', 24.5)], {})).toBe(0);
  });

  it('offers half-hour seatings from 5pm to 9:30pm and builds the local date-time', () => {
    expect(SEATINGS[0]).toBe('17:00');
    expect(SEATINGS.at(-1)).toBe('21:30');
    expect(SEATINGS).toHaveLength(10);
    expect(reservedAt('2026-12-20', '19:30')).toBe('2026-12-20T19:30:00');
  });

  it('counts whole minutes waited, never negative', () => {
    const now = Date.parse('2026-12-05T19:45:30Z');
    expect(minutesSince('2026-12-05T19:00:00Z', now)).toBe(45);
    expect(minutesSince('2026-12-05T20:00:00Z', now)).toBe(0);
  });

  it('turns the basket into order lines, leaving out items taken back to zero', () => {
    expect(basketLines({ 5: 2, 6: 0, 7: 1 })).toEqual([{ menuItemId: 5, quantity: 2 }, { menuItemId: 7, quantity: 1 }]);
  });

  it('works out tax like the folio does: to the cent, halves up', () => {
    expect(taxOn(28)).toBe(3.22);
    expect(taxOn(64)).toBe(7.36);
    // 1.00 * 11.5% = 0.115 -> 0.12
    expect(taxOn(1)).toBe(0.12);
  });
});
