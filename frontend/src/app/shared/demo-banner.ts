import { Component, computed, inject } from '@angular/core';
import { MatIconModule } from '@angular/material/icon';
import { DemoInfoService, resetsIn } from '../core/demo-info';

/** Across the top of every page on the public demo; nothing anywhere else. */
@Component({
  selector: 'app-demo-banner',
  imports: [MatIconModule],
  template: `
    @if (demo.isDemo()) {
      <div class="banner no-print" data-testid="demo-banner">
        <mat-icon>science</mat-icon>
        <span>Demo of a made-up hotel: no real bookings or cards. Anyone can see what you type, so don't enter real details.
          @if (resets(); as when) { Resets {{ when }}. }</span>
      </div>
    }
  `,
  styles: `
    .banner { display: flex; align-items: center; justify-content: center; gap: 8px; padding: 6px 16px;
      font: var(--mat-sys-body-small); background: #fff3cd; color: #5c4400; }
    mat-icon { flex: none; font-size: 18px; width: 18px; height: 18px; }
  `,
})
export class DemoBanner {
  protected readonly demo = inject(DemoInfoService);
  protected readonly resets = computed(() => {
    const at = this.demo.info()?.nextResetAt;
    return at ? resetsIn(at) : null;
  });

  constructor() {
    this.demo.load();
  }
}
