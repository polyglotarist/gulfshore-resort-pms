import { CurrencyPipe, DatePipe, Location } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, effect, inject, input, signal } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MatDialog } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { Observable } from 'rxjs';
import { DiningService } from '../core/api/dining.service';
import { Receipt, ReceiptChannel } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StayService } from '../core/api/stay.service';
import { SETTLEMENT_LABELS } from '../dining/dining-logic';
import { SendReceiptData, SendReceiptDialog } from './send-receipt-dialog';

/**
 * A room service receipt, to print, email or text: /receipts/orders/:id for staff, /stay/receipts/:id for the guest
 * (route data guest: true, so it's fetched from the guest's own endpoint and only their orders can be seen).
 */
@Component({
  selector: 'app-order-receipt',
  imports: [CurrencyPipe, DatePipe, MatButtonModule, MatIconModule, MatProgressSpinnerModule],
  template: `
    <div class="tools no-print">
      <button mat-button (click)="back()"><mat-icon>arrow_back</mat-icon>Back</button>
      <span class="spacer"></span>
      @if (receipt()) {
        <button mat-button (click)="send('EMAIL')"><mat-icon>mail</mat-icon>Email</button>
        <button mat-button (click)="send('SMS')"><mat-icon>sms</mat-icon>Text</button>
        <button mat-flat-button (click)="print()"><mat-icon>print</mat-icon>Print</button>
      }
    </div>

    @if (error(); as e) {
      <p class="error" role="alert">{{ e }}</p>
    } @else if (receipt(); as r) {
      <article class="receipt" data-testid="receipt">
        <header>
          <div class="brand">Gulfshore Resort</div>
          <div class="muted">Room service receipt</div>
        </header>
        <dl class="meta">
          <dt>Receipt</dt><dd data-receipt-number>{{ r.receiptNumber }}</dd>
          <dt>Guest</dt><dd>{{ r.guestName }}</dd>
          <dt>Room</dt><dd>{{ r.roomNumber }}</dd>
          <dt>Booking</dt><dd>{{ r.confirmationCode }}</dd>
          <dt>Ordered</dt><dd>{{ r.placedAt | date: 'MMM d, y, h:mm a' }}</dd>
          <dt>Delivered</dt><dd>{{ r.deliveredAt | date: 'MMM d, y, h:mm a' }}</dd>
        </dl>
        <table>
          <thead><tr><th>Item</th><th class="money">Qty</th><th class="money">Price</th><th class="money">Amount</th></tr></thead>
          <tbody>
            @for (l of r.lines; track $index) {
              <tr>
                <td>{{ l.menuItemName }}</td>
                <td class="money">{{ l.quantity }}</td>
                <td class="money">{{ l.unitPrice | currency: r.currency }}</td>
                <td class="money">{{ l.lineTotal | currency: r.currency }}</td>
              </tr>
            }
          </tbody>
          <tfoot>
            <tr><td colspan="3">Subtotal</td><td class="money">{{ r.subtotal | currency: r.currency }}</td></tr>
            <tr><td colspan="3">Tax 11.5%</td><td class="money">{{ r.tax | currency: r.currency }}</td></tr>
            <tr class="total"><td colspan="3">Total</td><td class="money" data-total>{{ r.total | currency: r.currency }}</td></tr>
          </tfoot>
        </table>
        <p class="paid" data-settlement>
          <strong>{{ settlement[r.settlement] }}</strong>
          @if (r.paymentRef) { · ref <code>{{ r.paymentRef }}</code> }
          @if (r.settlement === 'ROOM_CHARGE') { · on your bill, payable at check-out }
        </p>
        <footer class="muted">Thank you for staying with us.</footer>
      </article>
    } @else {
      <mat-spinner diameter="40" />
    }
  `,
  styles: `
    :host { display: block; }
    .tools { display: flex; flex-wrap: wrap; align-items: center; gap: 4px; max-width: 520px; margin: 0 auto 12px; }
    .spacer { flex: 1; }
    .receipt { max-width: 520px; margin: 0 auto; padding: 32px; background: white; color: #1b1b1b;
      border: 1px solid var(--mat-sys-outline-variant); border-radius: 12px; }
    header { text-align: center; margin-bottom: 20px; }
    .brand { font: var(--mat-sys-headline-small); }
    .muted { color: #5f6368; }
    .meta { display: grid; grid-template-columns: auto 1fr; gap: 4px 16px; margin: 0 0 20px; }
    .meta dt { color: #5f6368; }
    .meta dd { margin: 0; }
    table { width: 100%; border-collapse: collapse; }
    th, td { padding: 6px 0; text-align: left; }
    thead th { border-bottom: 1px solid #c4c7c5; font-weight: 500; }
    tfoot td { border-top: 1px solid #e0e0e0; }
    .total td { font-weight: 600; border-top: 2px solid #1b1b1b; }
    .money { text-align: right; }
    .paid { margin: 20px 0 8px; }
    footer { text-align: center; margin-top: 24px; }
    .error { color: var(--mat-sys-error); text-align: center; }
    mat-spinner { margin: 48px auto; }
    @media print { .receipt { border: none; padding: 0; } }
  `,
})
export class OrderReceipt {
  private readonly dining = inject(DiningService);
  private readonly stay = inject(StayService);
  private readonly location = inject(Location);
  private readonly dialog = inject(MatDialog);

  /** From the route. */
  readonly id = input.required<string>();
  /** Route data: the guest's own receipt rather than staff's. */
  readonly guest = input(false);

  protected readonly receipt = signal<Receipt | null>(null);
  protected readonly error = signal<string | null>(null);
  protected readonly settlement = SETTLEMENT_LABELS;

  constructor() {
    effect(() => {
      const id = Number(this.id());
      const load: Observable<Receipt> = this.guest() ? this.stay.receipt(id) : this.dining.receipt(id);
      load.subscribe({
        next: (r) => this.receipt.set(r),
        error: (err: HttpErrorResponse) =>
          this.error.set(err.status === 404 ? 'No such receipt.' : problemMessage(err)),
      });
    });
  }

  back(): void {
    this.location.back();
  }

  send(channel: ReceiptChannel): void {
    this.dialog.open<SendReceiptDialog, SendReceiptData>(SendReceiptDialog, {
      data: { source: this.guest() ? 'my-order' : 'order', id: Number(this.id()), channel },
      width: '480px',
    });
  }

  print(): void {
    window.print();
  }
}
