import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { SILENT } from './api/http-context';

export interface DemoInfo {
  demo: boolean;
  /** ISO instant; only on the public demo. */
  nextResetAt: string | null;
}

/** Whether this is the public demo. Asked once per page load; a failure just means "not the demo". */
@Injectable({ providedIn: 'root' })
export class DemoInfoService {
  private readonly http = inject(HttpClient);
  readonly info = signal<DemoInfo | null>(null);
  readonly isDemo = computed(() => this.info()?.demo ?? false);
  private loaded = false;

  load(): void {
    if (this.loaded) return;
    this.loaded = true;
    this.http.get<DemoInfo>('/api/v1/public/demo-info', { context: new HttpContext().set(SILENT, true) }).subscribe({
      next: (info) => this.info.set(info),
      error: () => this.info.set({ demo: false, nextResetAt: null }),
    });
  }
}

/** "in 5 hours", "in 40 minutes", "soon": how long until the demo data is reset. */
export function resetsIn(nextResetAt: string, now = Date.now()): string {
  const minutes = Math.round((Date.parse(nextResetAt) - now) / 60_000);
  if (minutes < 5) return 'soon';
  return minutes < 90 ? `in ${minutes} minutes` : `in ${Math.round(minutes / 60)} hours`;
}
