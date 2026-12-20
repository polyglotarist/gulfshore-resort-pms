/** Types that mirror the Gulfshore API's JSON. */

export type Role =
  | 'ADMIN'
  | 'MANAGER'
  | 'RECEPTIONIST'
  | 'HOUSEKEEPER'
  | 'CONCIERGE'
  | 'FNB_STAFF'
  | 'SPA_STAFF'
  | 'GUEST';

export interface LoginResponse {
  accessToken: string;
  tokenType: string;
  expiresInSeconds: number;
}

/** Spring Data page, serialised VIA_DTO. */
export interface Page<T> {
  content: T[];
  page: { size: number; number: number; totalElements: number; totalPages: number };
}

/** RFC 9457 problem detail returned by GlobalExceptionHandler. */
export interface ProblemDetail {
  title?: string;
  detail?: string;
  status?: number;
  fieldErrors?: Record<string, string>;
}

export type RoomStatus = 'VACANT_CLEAN' | 'VACANT_DIRTY' | 'OCCUPIED' | 'OUT_OF_ORDER';

export interface Room {
  id: number;
  number: string;
  floor: number;
  viewType: string;
  status: RoomStatus;
  roomTypeCode: string;
  roomTypeName: string;
}

export interface RoomType {
  id: number;
  code: string;
  name: string;
  maxOccupancy: number;
  baseRate: number;
  description: string | null;
}

export interface CreateRoomRequest {
  number: string;
  floor: number;
  viewType: string;
  roomTypeId: number;
}

export interface Guest {
  id: number;
  firstName: string;
  lastName: string;
  email: string;
  phone: string | null;
  nationality: string | null;
  dateOfBirth: string | null;
  vip: boolean;
  preferredPillow: string | null;
  allergies: string | null;
  specialRequests: string | null;
  anonymised: boolean;
}

export type GuestRequest = Omit<Guest, 'id' | 'anonymised'>;

export type RatePlan = 'BEST_AVAILABLE' | 'NON_REFUNDABLE' | 'BREAKFAST_INCLUDED';

export type ReservationStatus = 'CONFIRMED' | 'CHECKED_IN' | 'CHECKED_OUT' | 'CANCELLED' | 'NO_SHOW';

export interface Reservation {
  id: number;
  confirmationCode: string;
  guestId: number;
  guestName: string;
  guestEmail: string;
  roomId: number;
  roomNumber: string;
  roomTypeCode: string;
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
  status: ReservationStatus;
  ratePlan: RatePlan;
  nightlyRate: number;
  totalAmount: number;
  cancellationFee: number | null;
}

export interface CreateReservationRequest {
  guestId: number;
  roomTypeId: number;
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
  ratePlan: RatePlan;
}

export interface BoardEntry {
  reservation: Reservation;
  roomStatus: RoomStatus;
}

export interface FrontDeskBoard {
  date: string;
  arrivals: BoardEntry[];
  departures: BoardEntry[];
  inHouse: BoardEntry[];
}

export interface CheckInResponse {
  reservation: Reservation;
  keyCardCode: string;
}

export type ChargeOutlet = 'ROOM' | 'ROOM_SERVICE' | 'RESTAURANT' | 'SPA' | 'MINIBAR' | 'PENALTY' | 'OTHER';
export type PaymentMethod = 'CARD' | 'CASH';

export interface Charge {
  id: number;
  outlet: ChargeOutlet;
  description: string;
  amount: number;
  taxAmount: number;
  postedAt: string;
}

export interface Payment {
  id: number;
  method: PaymentMethod;
  amount: number;
  transactionRef: string;
  paidAt: string;
}

export interface Folio {
  id: number;
  reservationId: number;
  confirmationCode: string;
  status: 'OPEN' | 'SETTLED';
  currency: string;
  charges: Charge[];
  payments: Payment[];
  totalCharges: number;
  totalPaid: number;
  balance: number;
}

export interface PostChargeRequest {
  outlet: ChargeOutlet;
  description: string;
  amount: number;
}

export interface PaymentRequest {
  method: PaymentMethod;
  amount: number;
  /** For CARD: a token from the payment gateway (the mock gateway accepts tok_visa and declines tok_decline). */
  cardToken?: string;
}

export interface EmployeeRequest {
  firstName: string;
  lastName: string;
  department: Department;
  position: string;
}

export interface Shift {
  id: number;
  employeeId: number;
  employeeName: string;
  date: string;
  /** HH:mm:ss */
  startTime: string;
  endTime: string;
  /** The end time is on the next day (e.g. 23:00–07:00). */
  endsNextDay: boolean;
  notes: string | null;
}

export interface ShiftRequest {
  employeeId: number;
  date: string;
  startTime: string;
  endTime: string;
  notes: string | null;
}

export type TaskType = 'DEPARTURE_CLEAN' | 'STAYOVER' | 'TURNDOWN' | 'MAINTENANCE';
export type TaskPriority = 'LOW' | 'NORMAL' | 'HIGH';
export type TaskStatus = 'PENDING' | 'IN_PROGRESS' | 'DONE' | 'INSPECTED';

export interface Task {
  id: number;
  roomId: number;
  roomNumber: string;
  type: TaskType;
  priority: TaskPriority;
  status: TaskStatus;
  assignedToId: number | null;
  assignedToName: string | null;
  scheduledFor: string;
  notes: string | null;
  completedAt: string | null;
}

export type Department = 'MANAGEMENT' | 'FRONT_OFFICE' | 'HOUSEKEEPING' | 'FOOD_AND_BEVERAGE' | 'SPA' | 'CONCIERGE';

export interface Employee {
  id: number;
  firstName: string;
  lastName: string;
  department: Department;
  position: string;
  email: string | null;
  active: boolean;
}

export type MenuCategory = 'BREAKFAST' | 'STARTER' | 'MAIN' | 'DESSERT' | 'DRINK';
export type OrderStatus = 'PLACED' | 'PREPARING' | 'DELIVERED' | 'CANCELLED';
/** How a room service order is paid at delivery: on the bill, or at the door. */
export type OrderSettlement = 'ROOM_CHARGE' | 'CARD' | 'CASH';

export interface MenuItem {
  id: number;
  name: string;
  category: MenuCategory;
  price: number;
}

export interface OrderLine {
  menuItemName: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
}

export interface RoomServiceOrder {
  id: number;
  reservationId: number;
  roomNumber: string;
  status: OrderStatus;
  lines: OrderLine[];
  total: number;
  notes: string | null;
  placedAt: string;
  deliveredAt: string | null;
  /** Set on delivery. */
  tax: number | null;
  settlement: OrderSettlement | null;
  paymentRef: string | null;
}

/** A delivered room service order as a receipt. */
export interface Receipt {
  receiptNumber: string;
  orderId: number;
  guestName: string;
  roomNumber: string;
  confirmationCode: string;
  placedAt: string;
  deliveredAt: string;
  lines: OrderLine[];
  subtotal: number;
  tax: number;
  total: number;
  currency: string;
  settlement: OrderSettlement;
  paymentRef: string | null;
}

export type ReceiptChannel = 'EMAIL' | 'SMS';

/** A receipt that was emailed or texted. Simulated: nothing really went out, the message is a preview. */
export interface ReceiptSent {
  channel: ReceiptChannel;
  sentTo: string;
  message: string;
  simulated: boolean;
}

export interface TableBooking {
  id: number;
  guestName: string;
  partySize: number;
  reservedAt: string;
  notes: string | null;
}

export interface InHouseGuest {
  reservationId: number;
  roomNumber: string;
  guestName: string;
}

export interface RateQuote {
  ratePlan: RatePlan;
  refundable: boolean;
  nightlyRate: number;
  roomTotal: number;
  tax: number;
  total: number;
}

/** A room type that fits the party for the dates searched (public booking site). */
export interface StayOption {
  roomTypeId: number;
  code: string;
  name: string;
  description: string;
  maxOccupancy: number;
  roomsLeft: number;
  nights: number;
  rates: RateQuote[];
}

export interface RegisterRequest {
  firstName: string;
  lastName: string;
  email: string;
  password: string;
  phone: string | null;
}

export interface GuestBookingRequest {
  roomTypeId: number;
  checkIn: string;
  checkOut: string;
  adults: number;
  children: number;
  ratePlan: RatePlan;
  cardToken: string;
}
