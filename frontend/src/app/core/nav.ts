import { Role } from './api/models';
import { STAFF } from './auth/roles';

export interface NavItem {
  label: string;
  icon: string;
  path: string;
  roles: readonly Role[];
}

/** The side menu. Each screen lists the roles that may open it, matching the API's @PreAuthorize rules. */
export const NAV_ITEMS: readonly NavItem[] = [
  { label: 'Dashboard', icon: 'space_dashboard', path: '/', roles: STAFF },
  { label: 'Front desk', icon: 'concierge', path: '/front-desk', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST'] },
  { label: 'New booking', icon: 'add_circle', path: '/book', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST'] },
  { label: 'Guests', icon: 'groups', path: '/guests', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'CONCIERGE'] },
  { label: 'Availability', icon: 'event_available', path: '/availability', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'CONCIERGE'] },
  { label: 'Housekeeping', icon: 'cleaning_services', path: '/housekeeping', roles: ['ADMIN', 'MANAGER', 'HOUSEKEEPER'] },
  { label: 'Dining', icon: 'restaurant', path: '/dining', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF', 'CONCIERGE'] },
  { label: 'Rooms', icon: 'meeting_room', path: '/rooms', roles: ['ADMIN', 'MANAGER', 'RECEPTIONIST', 'HOUSEKEEPER', 'CONCIERGE'] },
  { label: 'Staff', icon: 'badge', path: '/staff', roles: ['ADMIN', 'MANAGER'] },
  { label: 'My shifts', icon: 'schedule', path: '/my-shifts', roles: STAFF },
];

/** The roles allowed on a screen, for its route's roleGuard. */
export function rolesFor(path: string): readonly Role[] {
  return NAV_ITEMS.find((item) => item.path === path)!.roles;
}
