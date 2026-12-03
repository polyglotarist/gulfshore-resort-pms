import { HttpContextToken } from '@angular/common/http';

/** Set on a request whose errors the calling component shows itself (no global snackbar). */
export const SILENT = new HttpContextToken<boolean>(() => false);
