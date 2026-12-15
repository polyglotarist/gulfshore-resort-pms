import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, isDevMode, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatChipsModule } from '@angular/material/chips';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { ActivatedRoute, Router, RouterLink } from '@angular/router';
import { Role } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { AuthService } from '../core/auth/auth.service';
import { STAFF, roleLabel } from '../core/auth/roles';
import { DemoInfoService } from '../core/demo-info';
import { DemoBanner } from '../shared/demo-banner';

const REASONS: Record<string, string> = {
  expired: 'Your session has ended. Please log in again.',
  'staff-only': 'This app is for Gulfshore staff. Guests: book and see your trips on the booking site (link below).',
};

@Component({
  selector: 'app-login',
  imports: [
    DemoBanner,
    RouterLink,
    ReactiveFormsModule,
    MatButtonModule,
    MatCardModule,
    MatChipsModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressBarModule,
  ],
  templateUrl: './login.html',
  styleUrl: './login.scss',
})
export class Login {
  private readonly auth = inject(AuthService);
  private readonly router = inject(Router);
  private readonly route = inject(ActivatedRoute);

  protected readonly form = inject(FormBuilder).nonNullable.group({
    email: ['', [Validators.required, Validators.email]],
    password: ['', Validators.required],
  });
  protected readonly busy = signal(false);
  protected readonly error = signal<string | null>(REASONS[this.route.snapshot.queryParamMap.get('reason') ?? ''] ?? null);
  protected readonly hidePassword = signal(true);

  private readonly demo = inject(DemoInfoService);

  /** One-click logins for the dev data seeder's accounts; only offered locally and on the public demo. */
  protected readonly demoRoles = computed<readonly Role[]>(() =>
    isDevMode() || location.hostname === 'localhost' || this.demo.isDemo() ? STAFF : []);
  protected readonly roleLabel = roleLabel;

  useDemo(role: Role): void {
    this.form.setValue({ email: `${role.toLowerCase()}@gulfshore.test`, password: 'Admin123!' });
    this.submit();
  }

  submit(): void {
    if (this.form.invalid || this.busy()) {
      this.form.markAllAsTouched();
      return;
    }
    this.busy.set(true);
    this.error.set(null);
    const { email, password } = this.form.getRawValue();
    this.auth.login(email, password).subscribe({
      next: (user) => {
        this.busy.set(false);
        if (!STAFF.includes(user.role)) {
          this.auth.logout();
          this.error.set(REASONS['staff-only']);
          return;
        }
        this.router.navigateByUrl(this.route.snapshot.queryParamMap.get('returnUrl') ?? '/');
      },
      error: (err: HttpErrorResponse) => {
        this.busy.set(false);
        this.error.set(err.status === 401 ? 'Wrong email or password.' : problemMessage(err));
      },
    });
  }
}
