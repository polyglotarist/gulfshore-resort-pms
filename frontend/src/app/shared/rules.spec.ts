import { parseIsoDate } from './dates';
import { nightlyRate } from './rate-plans';
import { cancellationFee, freeCancellationUntil } from './reservation-status';
import { reservation } from '../../testing/reservations';

describe('rate plans', () => {
  it('match the API: base × multiplier, half-up to the cent', () => {
    expect(nightlyRate(389, 'BEST_AVAILABLE')).toBe(389);
    expect(nightlyRate(389, 'NON_REFUNDABLE')).toBe(350.1);
    expect(nightlyRate(389, 'BREAKFAST_INCLUDED')).toBe(447.35);
    // 429 × 1.15 = 493.35; 689 × 0.9 = 620.1
    expect(nightlyRate(429, 'BREAKFAST_INCLUDED')).toBe(493.35);
    expect(nightlyRate(689, 'NON_REFUNDABLE')).toBe(620.1);
  });
});

describe('cancellation', () => {
  it('is free until 48 hours before midnight on the arrival day', () => {
    const r = reservation({ checkIn: '2027-03-20' });

    expect(freeCancellationUntil(r)).toEqual(new Date(2027, 2, 18));
    expect(cancellationFee(r, new Date(2027, 2, 17, 23, 59))).toBe(0);
    expect(cancellationFee(r, new Date(2027, 2, 18, 0, 1))).toBe(389);
  });

  it('always costs a night on a non-refundable rate', () => {
    const r = reservation({ checkIn: '2027-03-20', ratePlan: 'NON_REFUNDABLE', nightlyRate: 350.1 });

    expect(cancellationFee(r, new Date(2027, 0, 1))).toBe(350.1);
  });
});

describe('parseIsoDate', () => {
  it('reads yyyy-MM-dd as a local date and rejects anything else', () => {
    expect(parseIsoDate('2027-01-05')).toEqual(new Date(2027, 0, 5));
    expect(parseIsoDate('2027-02-30')).toBeNull();
    expect(parseIsoDate('next tuesday')).toBeNull();
    expect(parseIsoDate(undefined)).toBeNull();
  });
});
