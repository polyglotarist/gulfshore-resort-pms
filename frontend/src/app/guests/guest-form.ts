import { Component, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatCheckboxModule } from '@angular/material/checkbox';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { Router, RouterLink } from '@angular/router';
import { Guest, GuestRequest } from '../core/api/models';
import { GuestsService } from '../core/api/guests.service';
import { isoDate } from '../shared/dates';

/** New guest (/guests/new) or edit (/guests/:id/edit). */
@Component({
  selector: 'app-guest-form',
  imports: [
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatCheckboxModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatSelectModule,
  ],
  templateUrl: './guest-form.html',
  styleUrl: './guests.scss',
})
export class GuestForm {
  private readonly api = inject(GuestsService);
  private readonly router = inject(Router);
  private readonly snackBar = inject(MatSnackBar);

  /** Route parameter :id when editing. */
  readonly id = input<string>();
  /** Query parameter: "book" sends a new guest straight on to the booking screen. */
  readonly returnTo = input<string>();

  protected readonly saving = signal(false);
  protected readonly loaded = signal(false);
  protected readonly maxBirthDate = isoDate(new Date());

  protected readonly form = inject(FormBuilder).nonNullable.group({
    firstName: ['', [Validators.required, Validators.maxLength(100)]],
    lastName: ['', [Validators.required, Validators.maxLength(100)]],
    email: ['', [Validators.required, Validators.email]],
    phone: ['', Validators.maxLength(30)],
    nationality: ['', Validators.pattern(/^[A-Za-z]{2}$/)],
    dateOfBirth: [''],
    vip: [false],
    preferredPillow: [''],
    allergies: ['', Validators.maxLength(255)],
    specialRequests: ['', Validators.maxLength(1000)],
  });

  constructor() {
    effect(() => {
      const id = this.id();
      if (id) {
        this.api.get(Number(id)).subscribe((guest) => {
          this.form.patchValue(toForm(guest));
          this.loaded.set(true);
        });
      } else {
        this.loaded.set(true);
      }
    });
  }

  save(): void {
    if (this.form.invalid || this.saving()) {
      this.form.markAllAsTouched();
      return;
    }
    this.saving.set(true);
    const request = toRequest(this.form.getRawValue());
    const id = this.id();
    const call = id ? this.api.update(Number(id), request) : this.api.create(request);
    call.subscribe({
      next: (guest) => {
        this.snackBar.open(id ? 'Guest updated' : `${guest.firstName} ${guest.lastName} added`, undefined, { duration: 3000 });
        if (!id && this.returnTo() === 'book') {
          this.router.navigate(['/book'], { queryParams: { guestId: guest.id } });
        } else {
          this.router.navigate(['/guests', guest.id]);
        }
      },
      error: () => this.saving.set(false),
    });
  }
}

type FormValue = ReturnType<GuestForm['form']['getRawValue']>;

function toForm(guest: Guest): Partial<FormValue> {
  return {
    firstName: guest.firstName,
    lastName: guest.lastName,
    email: guest.email,
    phone: guest.phone ?? '',
    nationality: guest.nationality ?? '',
    dateOfBirth: guest.dateOfBirth ?? '',
    vip: guest.vip,
    preferredPillow: guest.preferredPillow ?? '',
    allergies: guest.allergies ?? '',
    specialRequests: guest.specialRequests ?? '',
  };
}

/** Blank optional fields go to the API as null, and the country code in capitals. */
function toRequest(value: FormValue): GuestRequest {
  const blankToNull = (s: string) => (s.trim() ? s.trim() : null);
  return {
    firstName: value.firstName.trim(),
    lastName: value.lastName.trim(),
    email: value.email.trim(),
    phone: blankToNull(value.phone),
    nationality: blankToNull(value.nationality)?.toUpperCase() ?? null,
    dateOfBirth: blankToNull(value.dateOfBirth),
    vip: value.vip,
    preferredPillow: blankToNull(value.preferredPillow),
    allergies: blankToNull(value.allergies),
    specialRequests: blankToNull(value.specialRequests),
  };
}
