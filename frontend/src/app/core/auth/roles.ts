import { Role } from '../api/models';

/** Every role that works at the hotel; GUEST has no staff screens. */
export const STAFF: readonly Role[] = [
  'ADMIN',
  'MANAGER',
  'RECEPTIONIST',
  'HOUSEKEEPER',
  'CONCIERGE',
  'FNB_STAFF',
  'SPA_STAFF',
];

const LABELS: Record<Role, string> = {
  ADMIN: 'Admin',
  MANAGER: 'Manager',
  RECEPTIONIST: 'Receptionist',
  HOUSEKEEPER: 'Housekeeper',
  CONCIERGE: 'Concierge',
  FNB_STAFF: 'F&B staff',
  SPA_STAFF: 'Spa staff',
  GUEST: 'Guest',
};

export function roleLabel(role: Role): string {
  return LABELS[role];
}
