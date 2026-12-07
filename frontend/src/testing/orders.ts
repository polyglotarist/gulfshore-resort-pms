import { Receipt, RoomServiceOrder } from '../app/core/api/models';

/** A room service order as the API returns it: one grouper sandwich, room 412 unless told otherwise. */
export function order(id: number, status: RoomServiceOrder['status'], room = '412', overrides: Partial<RoomServiceOrder> = {}): RoomServiceOrder {
  return {
    id, reservationId: id, roomNumber: room, status, notes: null, placedAt: new Date().toISOString(), deliveredAt: null,
    lines: [{ menuItemName: 'Blackened Grouper Sandwich', quantity: 1, unitPrice: 24, lineTotal: 24 }], total: 24,
    tax: null, settlement: null, paymentRef: null,
    ...overrides,
  };
}

/** The receipt of two key lime pies paid by card: 28.00 + 3.22 tax. */
export function receipt(overrides: Partial<Receipt> = {}): Receipt {
  return {
    receiptNumber: 'RS-000009', orderId: 9, guestName: 'Amelia Hart', roomNumber: '412', confirmationCode: 'GSABC12345',
    placedAt: '2026-12-07T19:00:00Z', deliveredAt: '2026-12-07T19:25:00Z',
    lines: [{ menuItemName: 'Key Lime Pie', quantity: 2, unitPrice: 14, lineTotal: 28 }],
    subtotal: 28, tax: 3.22, total: 31.22, currency: 'USD', settlement: 'CARD', paymentRef: 'MOCK-1234ABCD',
    ...overrides,
  };
}
