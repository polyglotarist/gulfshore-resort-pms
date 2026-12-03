import { Guest, Reservation } from '../app/core/api/models';
import { addDays, isoDate } from '../app/shared/dates';

export function guest(overrides: Partial<Guest> = {}): Guest {
  return {
    id: 7,
    firstName: 'Amelia',
    lastName: 'Hart',
    email: 'amelia.hart@example.com',
    phone: '+1 239 555 0142',
    nationality: 'US',
    dateOfBirth: '1985-04-12',
    vip: true,
    preferredPillow: 'FEATHER',
    allergies: 'Shellfish',
    specialRequests: null,
    anonymised: false,
    ...overrides,
  };
}

/** A confirmed 3-night Gulf View King stay starting `daysAhead` from today. */
export function reservation(overrides: Partial<Reservation> = {}, daysAhead = 10): Reservation {
  const checkIn = addDays(new Date(), daysAhead);
  return {
    id: 31,
    confirmationCode: 'GS7K2M9QXA',
    guestId: 7,
    guestName: 'Amelia Hart',
    guestEmail: 'amelia.hart@example.com',
    roomId: 412,
    roomNumber: '412',
    roomTypeCode: 'GVK',
    checkIn: isoDate(checkIn),
    checkOut: isoDate(addDays(checkIn, 3)),
    adults: 2,
    children: 0,
    status: 'CONFIRMED',
    ratePlan: 'BEST_AVAILABLE',
    nightlyRate: 389,
    totalAmount: 1167,
    cancellationFee: null,
    ...overrides,
  };
}
