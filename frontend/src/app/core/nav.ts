import { Role } from './api/models';
import { STAFF } from './auth/roles';

export interface NavItem {
  label: string;
  icon: string;
  path: string;
  roles: readonly Role[];
}

/** The side menu. Each screen lists the roles that may open it, matching the API's @PreAuthorize rules. */
export const NAV_ITEMS: readonly NavItem[] = [{ label: 'Dashboard', icon: 'space_dashboard', path: '/', roles: STAFF }];
