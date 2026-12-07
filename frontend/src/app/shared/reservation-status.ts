import { Reservation, ReservationStatus } from '../core/api/models';
import { parseIsoDate } from './dates';
import { ratePlan } from './rate-plans';

export const RESERVATION_STATUS: Record<ReservationStatus, { label: string; css: string }> = {
  CONFIRMED: { label: 'Confirmed', css: 'clean' },
  CHECKED_IN: { label: 'In house', css: 'occupied' },
  CHECKED_OUT: { label: 'Checked out', css: 'neutral' },
  CANCELLED: { label: 'Cancelled', css: 'ooo' },
  NO_SHOW: { label: 'No-show', css: 'dirty' },
};

/** 48 hours before midnight on the arrival day: the API's free-cancellation deadline. */
export function freeCancellationUntil(reservation: Reservation): Date {
  return cancellationDeadline(reservation.checkIn);
}

/** The same deadline from an arrival date alone (before anything is booked). */
export function cancellationDeadline(checkIn: string): Date {
  const deadline = parseIsoDate(checkIn)!;
  deadline.setHours(deadline.getHours() - 48);
  return deadline;
}

/** What cancelling now would cost: one night if it's late or the rate is non-refundable. */
export function cancellationFee(reservation: Reservation, now = new Date()): number {
  const late = now > freeCancellationUntil(reservation);
  return late || !ratePlan(reservation.ratePlan).refundable ? reservation.nightlyRate : 0;
}
