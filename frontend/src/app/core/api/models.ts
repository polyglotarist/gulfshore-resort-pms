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
