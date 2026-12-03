import { BoardEntry, Folio, RoomStatus } from '../app/core/api/models';
import { reservation } from './reservations';

export function folio(overrides: Partial<Folio> = {}): Folio {
  return {
    id: 90,
    reservationId: 31,
    confirmationCode: 'GS7K2M9QXA',
    status: 'OPEN',
    currency: 'USD',
    charges: [{ id: 1, outlet: 'ROOM', description: 'Room 412, 3 nights', amount: 1167, taxAmount: 134.21, postedAt: '2026-12-03T15:00:00Z' }],
    payments: [],
    totalCharges: 1301.21,
    totalPaid: 0,
    balance: 1301.21,
    ...overrides,
  };
}

export function entry(id: number, roomNumber: string, roomStatus: RoomStatus, status: 'CONFIRMED' | 'CHECKED_IN' = 'CONFIRMED', daysAhead = 0): BoardEntry {
  return { reservation: reservation({ id, roomNumber, roomId: Number(roomNumber), status, confirmationCode: `GS${id}` }, daysAhead), roomStatus };
}
