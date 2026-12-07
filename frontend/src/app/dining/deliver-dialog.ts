import { CurrencyPipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule, MatDialogRef } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { MatRadioModule } from '@angular/material/radio';
import { MatSelectModule } from '@angular/material/select';
import { MatFormFieldModule } from '@angular/material/form-field';
import { DiningService } from '../core/api/dining.service';
import { OrderSettlement, RoomServiceOrder } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { taxOn } from '../shared/tax';
import { TEST_CARDS } from '../shared/test-cards';

/**
 * At the door: the order goes on the bill either way; the guest can also pay for it there and then.
 * A declined card keeps the dialog open with the reason, so another card or cash can be tried.
 * Closes with the delivered order.
 */
@Component({
  selector: 'app-deliver-dialog',
  imports: [CurrencyPipe, FormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatIconModule, MatRadioModule, MatSelectModule],
  template: `
    <h2 mat-dialog-title>Deliver to room {{ order.roomNumber }}</h2>
    <mat-dialog-content>
      <ul class="lines">
        @for (l of order.lines; track $index) {
          <li><span>{{ l.quantity }}× {{ l.menuItemName }}</span><span>{{ l.lineTotal | currency }}</span></li>
        }
      </ul>
      <dl class="sums">
        <dt>Subtotal</dt><dd>{{ order.total | currency }}</dd>
        <dt>Tax 11.5%</dt><dd>{{ tax | currency }}</dd>
        <dt class="total">Total</dt><dd class="total" data-total>{{ total | currency }}</dd>
      </dl>

      <mat-radio-group [(ngModel)]="settlement" class="how" aria-label="How is it paid?">
        <mat-radio-button value="ROOM_CHARGE">Charge to the room <span class="hint">paid at check-out</span></mat-radio-button>
        <mat-radio-button value="CARD">Card at the door</mat-radio-button>
        <mat-radio-button value="CASH">Cash at the door</mat-radio-button>
      </mat-radio-group>

      @if (settlement() === 'CARD') {
        <mat-form-field appearance="outline" class="card">
          <mat-label>Card</mat-label>
          <mat-select [(ngModel)]="cardToken">
            @for (c of cards; track c.token) { <mat-option [value]="c.token">{{ c.label }} (•••• {{ c.last4 }})</mat-option> }
          </mat-select>
        </mat-form-field>
      }

      @if (error(); as e) { <p class="error" role="alert"><mat-icon>error</mat-icon>{{ e }}</p> }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-button mat-dialog-close [disabled]="working()">Not yet</button>
      <button mat-flat-button class="confirm" (click)="deliver()" [disabled]="working()">{{ action() }}</button>
    </mat-dialog-actions>
  `,
  styles: `
    .lines { list-style: none; padding: 0; margin: 0 0 8px; }
    .lines li, .sums { display: flex; justify-content: space-between; gap: 16px; }
    .sums { display: grid; grid-template-columns: 1fr auto; margin: 0 0 16px; padding-top: 8px; border-top: 1px solid var(--mat-sys-outline-variant); }
    .sums dd { margin: 0; text-align: right; }
    .total { font-weight: 600; }
    .how { display: flex; flex-direction: column; margin-bottom: 8px; }
    .hint { color: var(--mat-sys-on-surface-variant); font: var(--mat-sys-body-small); margin-left: 6px; }
    .card { width: 100%; }
    .error { display: flex; align-items: center; gap: 8px; color: var(--mat-sys-error); }
  `,
})
export class DeliverDialog {
  private readonly api = inject(DiningService);
  private readonly ref = inject<MatDialogRef<DeliverDialog, RoomServiceOrder>>(MatDialogRef);
  protected readonly order = inject<RoomServiceOrder>(MAT_DIALOG_DATA);

  protected readonly cards = TEST_CARDS;
  protected readonly tax = taxOn(this.order.total);
  protected readonly total = Math.round((this.order.total + this.tax) * 100) / 100;
  protected readonly settlement = signal<OrderSettlement>('ROOM_CHARGE');
  protected readonly cardToken = signal(TEST_CARDS[0].token);
  protected readonly working = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly action = computed(() => (this.settlement() === 'ROOM_CHARGE' ? 'Deliver, charge room' : 'Take payment & deliver'));

  deliver(): void {
    this.working.set(true);
    this.error.set(null);
    const settlement = this.settlement();
    this.api.deliver(this.order.id, settlement, settlement === 'CARD' ? this.cardToken() : null).subscribe({
      next: (delivered) => this.ref.close(delivered),
      error: (err: HttpErrorResponse) => {
        this.working.set(false);
        this.error.set(err.status === 402 ? `${problemMessage(err)}. Nothing was charged; try another card or cash.` : problemMessage(err));
      },
    });
  }
}
