import { Room, RoomStatus, RoomType } from '../app/core/api/models';

export const TYPES: RoomType[] = [
  { id: 1, code: 'GVK', name: 'Gulf View King', maxOccupancy: 2, baseRate: 389, description: null },
  { id: 2, code: 'BDQ', name: 'Beachfront Double', maxOccupancy: 4, baseRate: 429, description: null },
  { id: 4, code: 'PHS', name: 'Penthouse Suite', maxOccupancy: 6, baseRate: 2400, description: null },
];

export function room(number: string, status: RoomStatus, type: RoomType = TYPES[0]): Room {
  return {
    id: Number(number),
    number,
    floor: Number(number.slice(0, -2)),
    viewType: 'GULF',
    status,
    roomTypeCode: type.code,
    roomTypeName: type.name,
  };
}

export function page<T>(content: T[]) {
  return { content, page: { size: 500, number: 0, totalElements: content.length, totalPages: 1 } };
}
