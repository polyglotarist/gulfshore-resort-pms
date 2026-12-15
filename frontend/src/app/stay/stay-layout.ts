import { Component, computed, inject } from '@angular/core';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatIconModule } from '@angular/material/icon';
import { AuthService } from '../core/auth/auth.service';
import { DemoBanner } from '../shared/demo-banner';

/** The booking site's frame: its own header, no staff navigation. */
@Component({
  selector: 'app-stay-layout',
  imports: [DemoBanner, RouterOutlet, RouterLink, RouterLinkActive, MatButtonModule, MatIconModule],
  template: `
    <app-demo-banner />
    <header class="top">
      <a class="brand" routerLink="/stay"><mat-icon>beach_access</mat-icon> Gulfshore Resort</a>
      <nav>
        <a mat-button routerLink="/stay" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Rooms &amp; rates</a>
        <a mat-button routerLink="/stay/trips" routerLinkActive="active">My trips</a>
        @if (guest()) { <a mat-button routerLink="/stay/room-service" routerLinkActive="active">Room service</a> }
      </nav>
      <span class="spacer"></span>
      @if (guest(); as g) {
        <span class="who" data-testid="guest-email">{{ g.email }}</span>
        <button mat-stroked-button (click)="signOut()">Sign out</button>
      } @else {
        <a mat-stroked-button routerLink="/stay/signin">Sign in</a>
      }
    </header>
    <main><router-outlet /></main>
    <footer>Gulfshore Resort · on the Gulf Coast · <a routerLink="/login">Staff sign-in</a></footer>
  `,
  styles: `
    :host { display: flex; flex-direction: column; min-height: 100vh; background: var(--mat-sys-surface); }
    .top { display: flex; align-items: center; gap: 12px; padding: 10px 24px; border-bottom: 1px solid var(--mat-sys-outline-variant); flex-wrap: wrap; }
    .brand { display: flex; align-items: center; gap: 8px; font: var(--mat-sys-title-large); color: var(--mat-sys-primary); text-decoration: none; }
    nav .active { background: var(--mat-sys-secondary-container); }
    .spacer { flex: 1; }
    .who { color: var(--mat-sys-on-surface-variant); }
    main { flex: 1; width: 100%; max-width: 1100px; margin: 0 auto; padding: 24px; box-sizing: border-box; }
    footer { padding: 16px 24px; color: var(--mat-sys-on-surface-variant); font: var(--mat-sys-body-small); text-align: center; }
  `,
})
export class StayLayout {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  /** Only a guest login counts here; a staff login is ignored on the booking site. */
  protected readonly guest = computed(() => {
    const user = this.auth.user();
    return user?.role === 'GUEST' && user.expiresAt > Date.now() ? user : null;
  });

  signOut(): void {
    this.auth.logout();
    this.router.navigate(['/stay']);
  }
}
