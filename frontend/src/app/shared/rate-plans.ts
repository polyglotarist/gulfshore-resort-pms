import { RatePlan } from '../core/api/models';

export interface RatePlanInfo {
  plan: RatePlan;
  label: string;
  description: string;
  /** Applied to the room type's base rate, as in the API's RatePlan enum. */
  multiplier: number;
  refundable: boolean;
}

export const RATE_PLANS: readonly RatePlanInfo[] = [
  { plan: 'BEST_AVAILABLE', label: 'Best available', description: 'Free cancellation until 48 hours before arrival', multiplier: 1, refundable: true },
  { plan: 'BREAKFAST_INCLUDED', label: 'Breakfast included', description: 'Daily breakfast; free cancellation until 48 hours before arrival', multiplier: 1.15, refundable: true },
  { plan: 'NON_REFUNDABLE', label: 'Non-refundable', description: '10% off; one night is charged if cancelled', multiplier: 0.9, refundable: false },
];

export function ratePlan(plan: RatePlan): RatePlanInfo {
  return RATE_PLANS.find((p) => p.plan === plan)!;
}

/** The nightly rate the API will charge: base × multiplier, rounded half-up to the cent. */
export function nightlyRate(baseRate: number, plan: RatePlan): number {
  return Math.round((baseRate * ratePlan(plan).multiplier + Number.EPSILON) * 100) / 100;
}
