import { RoomStatus } from '../core/api/models';

export interface StatusInfo {
  status: RoomStatus;
  label: string;
  icon: string;
  /** CSS class that sets --accent and --tile from the gs-* colours in styles.scss. */
  css: string;
}

export const STATUSES: readonly StatusInfo[] = [
  { status: 'VACANT_CLEAN', label: 'Ready to sell', icon: 'check_circle', css: 'clean' },
  { status: 'OCCUPIED', label: 'Occupied', icon: 'bed', css: 'occupied' },
  { status: 'VACANT_DIRTY', label: 'Needs cleaning', icon: 'cleaning_services', css: 'dirty' },
  { status: 'OUT_OF_ORDER', label: 'Out of order', icon: 'build', css: 'ooo' },
];

export function statusInfo(status: RoomStatus): StatusInfo {
  return STATUSES.find((s) => s.status === status)!;
}
