import { HttpErrorResponse } from '@angular/common/http';
import { Component, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { Router, RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatInputModule } from '@angular/material/input';
import { MatTabsModule } from '@angular/material/tabs';
import { Observable } from 'rxjs';
import { problemMessage } from '../core/api/problem';
import { AuthService, CurrentUser } from '../core/auth/auth.service';
import { DemoInfoService } from '../core/demo-info';

/** Made-up guests with a login (DemoDataSeeder). */
const DEMO_GUESTS = [
  { email: 'sofia.marchetti@example.com', label: 'Sofia: staying now, can order room service' },
  { email: 'amelia.hart@example.com', label: 'Amelia: past stay and one coming up' },
];
const DEMO_GUEST_PASSWORD = 'Guest123!';

/** /stay/signin: guests sign in or create an account, then go back to what they were doing. */
@Component({
  selector: 'app-guest-signin',
  imports: [ReactiveFormsModule, RouterLink, MatButtonModule, MatCardModule, MatFormFieldModule, MatInputModule, MatTabsModule],
  template: `
    <mat-card appearance="outlined" class="card">
      <h1>{{ returnUrl()?.startsWith('/stay/checkout') ? 'Sign in to finish your booking' : 'Your Gulfshore account' }}</h1>
      @if (reason() === 'expired') { <p class="note">Your session ended. Please sign in again.</p> }
      <mat-tab-group mat-stretch-tabs animationDuration="0ms" [selectedIndex]="tab()" (selectedIndexChange)="tab.set($event); error.set(null)">
        <mat-tab label="Sign in">
          <form [formGroup]="signIn" (ngSubmit)="submitSignIn()" novalidate class="form">
            <mat-form-field appearance="outline">
              <mat-label>Email</mat-label>
              <input matInput type="email" formControlName="email" autocomplete="email" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Password</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="current-password" />
            </mat-form-field>
            <button mat-flat-button type="submit" [disabled]="busy()">Sign in</button>
          </form>
        </mat-tab>
        <mat-tab label="Create account">
          <form [formGroup]="register" (ngSubmit)="submitRegister()" novalidate class="form">
            <div class="row">
              <mat-form-field appearance="outline">
                <mat-label>First name</mat-label>
                <input matInput formControlName="firstName" autocomplete="given-name" />
                @if (register.controls.firstName.invalid) { <mat-error>Required</mat-error> }
              </mat-form-field>
              <mat-form-field appearance="outline">
                <mat-label>Last name</mat-label>
                <input matInput formControlName="lastName" autocomplete="family-name" />
                @if (register.controls.lastName.invalid) { <mat-error>Required</mat-error> }
              </mat-form-field>
            </div>
            <mat-form-field appearance="outline">
              <mat-label>Email</mat-label>
              <input matInput type="email" formControlName="email" autocomplete="email" />
              @if (register.controls.email.invalid) { <mat-error>A valid email</mat-error> }
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Phone (optional)</mat-label>
              <input matInput type="tel" formControlName="phone" autocomplete="tel" />
            </mat-form-field>
            <mat-form-field appearance="outline">
              <mat-label>Password</mat-label>
              <input matInput type="password" formControlName="password" autocomplete="new-password" />
              <mat-hint>At least 8 characters</mat-hint>
              @if (register.controls.password.invalid) { <mat-error>At least 8 characters</mat-error> }
            </mat-form-field>
            <button mat-flat-button type="submit" [disabled]="busy()">Create account</button>
          </form>
        </mat-tab>
      </mat-tab-group>
      @if (error(); as e) { <p class="error" role="alert">{{ e }}</p> }
      @if (demo.isDemo()) {
        <section class="demo" aria-label="Demo guests">
          <span class="muted">Try it as a made-up guest:</span>
          @for (g of demoGuests; track g.email) {
            <button mat-stroked-button type="button" (click)="useDemo(g.email)" [disabled]="busy()">{{ g.label }}</button>
          }
        </section>
      }
      <p class="muted">Work here? <a routerLink="/login">Staff sign-in</a></p>
    </mat-card>
  `,
  styles: `
    .card { max-width: 480px; margin: 24px auto; padding: 24px; }
    h1 { margin: 0 0 8px; font: var(--mat-sys-headline-small); }
    .form { display: flex; flex-direction: column; gap: 4px; padding-top: 16px; }
    .row { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }
    .demo { display: flex; flex-direction: column; gap: 8px; margin-top: 16px; }
    .error { color: var(--mat-sys-error); }
    .note, .muted { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class GuestSignIn {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly fb = inject(FormBuilder).nonNullable;

  /** Loaded by the banner in the page's frame. */
  protected readonly demo = inject(DemoInfoService);
  protected readonly demoGuests = DEMO_GUESTS;

  readonly returnUrl = input<string>();
  readonly reason = input<string>();

  protected readonly tab = signal(0);
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(null);

  protected readonly signIn = this.fb.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly register = this.fb.group({
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    phone: [''],
    password: ['', [Validators.required, Validators.minLength(8), Validators.maxLength(72)]],
  });

  useDemo(email: string): void {
    this.signIn.setValue({ email, password: DEMO_GUEST_PASSWORD });
    this.submitSignIn();
  }

  submitSignIn(): void {
    if (this.signIn.invalid) {
      this.signIn.markAllAsTouched();
      this.error.set('Enter your email and password');
      return;
    }
    const { email, password } = this.signIn.getRawValue();
    this.run(this.auth.login(email, password), 'Wrong email or password');
  }

  submitRegister(): void {
    if (this.register.invalid) {
      this.register.markAllAsTouched();
      return;
    }
    const v = this.register.getRawValue();
    this.run(this.auth.register({ ...v, phone: v.phone.trim() || null }), null);
  }

  private run(request: Observable<CurrentUser>, unauthorised: string | null): void {
    this.busy.set(true);
    this.error.set(null);
    request.subscribe({
      next: (user) => {
        this.busy.set(false);
        if (user.role !== 'GUEST') {
          // a staff login has no bookings here; don't leave them signed in on the guest site
          this.auth.logout();
          this.error.set('That’s a staff login. Use Staff sign-in below.');
          return;
        }
        // only ever back into the booking site
        const back = this.returnUrl();
        this.router.navigateByUrl(back?.startsWith('/stay') ? back : '/stay/trips');
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(err.status === 401 && unauthorised ? unauthorised : problemMessage(err));
      },
    });
  }
}
