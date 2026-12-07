import { MenuCategory, MenuItem, OrderSettlement, OrderStatus } from '../core/api/models';

export const CATEGORY_LABELS: Record<MenuCategory, string> = {
  BREAKFAST: 'Breakfast',
  STARTER: 'Starters',
  MAIN: 'Mains',
  DESSERT: 'Desserts',
  DRINK: 'Drinks',
};

const ORDER: MenuCategory[] = ['BREAKFAST', 'STARTER', 'MAIN', 'DESSERT', 'DRINK'];

/** Menu grouped by course, in menu order; empty courses are left out. */
export function byCategory(items: MenuItem[]): { category: MenuCategory; label: string; items: MenuItem[] }[] {
  return ORDER.map((category) => ({ category, label: CATEGORY_LABELS[category], items: items.filter((i) => i.category === category) }))
    .filter((group) => group.items.length > 0);
}

/** Restaurant seatings: every half hour from 17:00 to 21:30. */
export const SEATINGS: string[] = Array.from({ length: 10 }, (_, i) => {
  const minutes = 17 * 60 + i * 30;
  return `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;
});

/** "2026-12-20" + "19:30" -> "2026-12-20T19:30:00", the API's local date-time. */
export function reservedAt(day: string, time: string): string {
  return `${day}T${time}:00`;
}

/** Order total for the basket, rounded to cents. */
export function basketTotal(menu: MenuItem[], quantities: Record<number, number>): number {
  const cents = menu.reduce((sum, item) => sum + Math.round(item.price * 100) * (quantities[item.id] ?? 0), 0);
  return cents / 100;
}

/** Minutes since an order was placed, for the kitchen's "waiting" label. */
export function minutesSince(iso: string, now: number = Date.now()): number {
  return Math.max(0, Math.floor((now - new Date(iso).getTime()) / 60000));
}

export const SETTLEMENT_LABELS: Record<OrderSettlement, string> = {
  ROOM_CHARGE: 'Charged to the room',
  CARD: 'Paid by card',
  CASH: 'Paid in cash',
};

/** What the guest sees for each order status. */
export const ORDER_STATUS: Record<OrderStatus, { label: string; css: string }> = {
  PLACED: { label: 'Sent to the kitchen', css: 'neutral' },
  PREPARING: { label: 'Being prepared', css: 'dirty' },
  DELIVERED: { label: 'Delivered', css: 'clean' },
  CANCELLED: { label: 'Cancelled', css: 'ooo' },
};

/** The basket as order lines, items with no quantity left out. */
export function basketLines(quantities: Record<number, number>): { menuItemId: number; quantity: number }[] {
  return Object.entries(quantities)
    .filter(([, quantity]) => quantity > 0)
    .map(([id, quantity]) => ({ menuItemId: Number(id), quantity }));
}
