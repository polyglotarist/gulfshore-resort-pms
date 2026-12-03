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
