import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, computed, effect, inject, input, signal } from '@angular/core';
import { FormBuilder, ReactiveFormsModule, Validators } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatButtonToggleModule } from '@angular/material/button-toggle';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { RouterLink } from '@angular/router';
import { ChargeOutlet, Folio, PaymentMethod, ReceiptChannel, Reservation } from '../core/api/models';
import { FoliosService } from '../core/api/folios.service';
import { FrontDeskService } from '../core/api/front-desk.service';
import { ReservationsService } from '../core/api/reservations.service';
import { AuthService } from '../core/auth/auth.service';
import { SendReceiptData, SendReceiptDialog } from '../receipts/send-receipt-dialog';
import { RESERVATION_STATUS } from '../shared/reservation-status';
import { TEST_CARDS } from '../shared/test-cards';

export const OUTLETS: { outlet: ChargeOutlet; label: string }[] = [
  { outlet: 'MINIBAR', label: 'Minibar' },
  { outlet: 'ROOM_SERVICE', label: 'Room service' },
  { outlet: 'RESTAURANT', label: 'Restaurant' },
  { outlet: 'SPA', label: 'Spa' },
  { outlet: 'OTHER', label: 'Other' },
];

const OUTLET_LABELS: Record<ChargeOutlet, string> = {
  ROOM: 'Room',
  ROOM_SERVICE: 'Room service',
  RESTAURANT: 'Restaurant',
  SPA: 'Spa',
  MINIBAR: 'Minibar',
  PENALTY: 'Penalty',
  OTHER: 'Other',
};

/** Money in two-decimal strings, so 0.1 + 0.2 style float errors never reach the API. */
function cents(value: number): number {
  return Math.round(value * 100) / 100;
}

/** /reservations/:id/folio: the guest's bill, payments, and check-out. */
@Component({
  selector: 'app-folio',
  imports: [
    CurrencyPipe,
    DatePipe,
    ReactiveFormsModule,
    RouterLink,
    MatButtonModule,
    MatButtonToggleModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatProgressSpinnerModule,
    MatSelectModule,
  ],
  templateUrl: './folio.html',
  styleUrl: './folio.scss',
})
export class FolioPage {
  private readonly folios = inject(FoliosService);
  private readonly reservations = inject(ReservationsService);
  private readonly frontDesk = inject(FrontDeskService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly dialog = inject(MatDialog);
  private readonly auth = inject(AuthService);
  private readonly fb = inject(FormBuilder);

  readonly id = input.required<string>();

  protected readonly folio = signal<Folio | null>(null);
  protected readonly reservation = signal<Reservation | null>(null);
  protected readonly failed = signal(false);
  protected readonly working = signal(false);

  /** Outlets and the concierge may post charges; payments and check-out are for the desk. */
  protected readonly canCharge = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF', 'SPA_STAFF', 'CONCIERGE']);
  protected readonly canTakePayment = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST']);
  private readonly canSeeReservation = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST', 'CONCIERGE']);
  protected readonly outlets = OUTLETS;
  protected readonly testCards = TEST_CARDS;
  protected readonly outletLabel = OUTLET_LABELS;
  protected readonly status = RESERVATION_STATUS;

  protected readonly open = computed(() => this.folio()?.status === 'OPEN');
  protected readonly totalTax = computed(() => cents((this.folio()?.charges ?? []).reduce((sum, c) => sum + c.taxAmount, 0)));
  protected readonly canCheckOut = computed(
    () => this.canTakePayment && this.reservation()?.status === 'CHECKED_IN' && (this.folio()?.balance ?? 1) <= 0,
  );

  protected readonly chargeForm = this.fb.nonNullable.group({
    outlet: ['MINIBAR' as ChargeOutlet, Validators.required],
    description: ['', [Validators.required, Validators.maxLength(255)]],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
  });

  protected readonly paymentForm = this.fb.nonNullable.group({
    method: ['CARD' as PaymentMethod],
    cardToken: ['tok_visa'],
    amount: [null as number | null, [Validators.required, Validators.min(0.01)]],
  });

  constructor() {
    effect(() => {
      const id = Number(this.id());
      // F&B and spa staff may post to a folio but not read the reservation (the API answers 403)
      if (this.canSeeReservation) {
        this.reservations.get(id).subscribe((r) => this.reservation.set(r));
      }
      this.folios.forReservation(id).subscribe({
        next: (f) => this.show(f),
        error: () => this.failed.set(true),
      });
    });
  }

  private show(folio: Folio): void {
    this.folio.set(folio);
    // offer to pay off the whole balance
    this.paymentForm.controls.amount.setValue(folio.balance > 0 ? folio.balance : null);
    const max = folio.balance > 0 ? folio.balance : 0.01;
    this.paymentForm.controls.amount.setValidators([Validators.required, Validators.min(0.01), Validators.max(max)]);
    this.paymentForm.controls.amount.updateValueAndValidity();
  }

  postCharge(): void {
    if (this.chargeForm.invalid || this.working()) {
      this.chargeForm.markAllAsTouched();
      return;
    }
    const value = this.chargeForm.getRawValue();
    this.working.set(true);
    this.folios
      .postCharge(this.folio()!.id, { outlet: value.outlet, description: value.description.trim(), amount: cents(value.amount!) })
      .subscribe({
        next: (folio) => {
          this.working.set(false);
          this.show(folio);
          this.chargeForm.reset({ outlet: value.outlet, description: '', amount: null });
          this.snackBar.open('Charge posted', undefined, { duration: 3000 });
        },
        error: () => this.working.set(false),
      });
  }

  takePayment(): void {
    if (this.paymentForm.invalid || this.working()) {
      this.paymentForm.markAllAsTouched();
      return;
    }
    const value = this.paymentForm.getRawValue();
    this.working.set(true);
    this.folios
      .pay(this.folio()!.id, {
        method: value.method,
        amount: cents(value.amount!),
        ...(value.method === 'CARD' ? { cardToken: value.cardToken } : {}),
      })
      .subscribe({
        next: (folio) => {
          this.working.set(false);
          this.show(folio);
          const last = folio.payments[folio.payments.length - 1];
          this.snackBar.open(`Payment received · ${last?.transactionRef ?? ''}`, undefined, { duration: 4000 });
        },
        // a declined card is a 402: the interceptor shows the gateway's reason
        error: () => this.working.set(false),
      });
  }

  checkOut(): void {
    this.working.set(true);
    this.frontDesk.checkOut(this.reservation()!.id).subscribe({
      next: (r) => {
        this.working.set(false);
        this.reservation.set(r);
        this.folios.forReservation(r.id).subscribe((f) => this.show(f));
        this.snackBar.open(`${r.guestName} checked out · room ${r.roomNumber} sent to housekeeping`, undefined, { duration: 5000 });
      },
      error: () => this.working.set(false),
    });
  }

  /** The same bill by email or text. */
  send(channel: ReceiptChannel): void {
    this.dialog.open<SendReceiptDialog, SendReceiptData>(SendReceiptDialog, {
      data: { source: 'bill', id: this.folio()!.id, channel },
      width: '480px',
    });
  }

  /** The bill as it stands; once settled, the final bill. Forms and navigation are left off the paper. */
  print(): void {
    window.print();
  }
}
