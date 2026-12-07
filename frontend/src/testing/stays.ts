import { RateQuote, StayOption } from '../app/core/api/models';

const quote = (ratePlan: RateQuote['ratePlan'], nightlyRate: number, nights: number): RateQuote => {
  const roomTotal = Math.round(nightlyRate * nights * 100) / 100;
  const tax = Math.round(roomTotal * 0.115 * 100) / 100;
  return { ratePlan, refundable: ratePlan !== 'NON_REFUNDABLE', nightlyRate, roomTotal, tax, total: Math.round((roomTotal + tax) * 100) / 100 };
};

/** A search result as the public API returns it: 3 nights, every rate plan quoted. */
export function stayOption(overrides: Partial<StayOption> = {}): StayOption {
  return {
    roomTypeId: 1,
    code: 'GVK',
    name: 'Gulf View King',
    description: 'King bed, private balcony facing the Gulf',
    maxOccupancy: 2,
    roomsLeft: 12,
    nights: 3,
    rates: [quote('BEST_AVAILABLE', 389, 3), quote('NON_REFUNDABLE', 350.1, 3), quote('BREAKFAST_INCLUDED', 447.35, 3)],
    ...overrides,
  };
}
