import { HttpErrorResponse } from '@angular/common/http';
import { Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { Observable } from 'rxjs';
import { DiningService } from '../core/api/dining.service';
import { ReceiptChannel, ReceiptSent } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { FoliosService } from '../core/api/folios.service';
import { StayService } from '../core/api/stay.service';

export interface SendReceiptData {
  /** An order's receipt sent by staff, the guest's own one, or a guest's whole bill. */
  source: 'order' | 'my-order' | 'bill';
  /** The order, or the folio for a bill. */
  id: number;
  channel: ReceiptChannel;
}

/**
 * Emails or texts a receipt or a bill. The address may be left blank for the one on the guest's profile, which isn't shown:
 * outlet staff don't see contact details. Afterwards it shows what was sent, and says so if it was only simulated.
 */
@Component({
  selector: 'app-send-receipt-dialog',
  imports: [FormsModule, MatButtonModule, MatDialogModule, MatFormFieldModule, MatIconModule, MatInputModule],
  template: `
    <h2 mat-dialog-title>{{ email ? 'Email' : 'Text' }} {{ data.source === 'bill' ? 'bill' : 'receipt' }}</h2>
    <mat-dialog-content>
      @if (sent(); as s) {
        <p role="status" data-sent>
          @if (s.simulated) {
            <strong>Demo: nothing was really sent.</strong> This would have gone to {{ s.sentTo }}:
          } @else {
            Sent to {{ s.sentTo }}:
          }
        </p>
        <pre data-message>{{ s.message }}</pre>
      } @else {
        <mat-form-field appearance="outline" class="to">
          <mat-label>{{ email ? 'Email address' : 'Mobile number' }}</mat-label>
          <input matInput [type]="email ? 'email' : 'tel'" [attr.autocomplete]="guest ? (email ? 'email' : 'tel') : 'off'"
            maxlength="255" [(ngModel)]="to" (keydown.enter)="send()" />
          <mat-hint>{{ hint() }}</mat-hint>
        </mat-form-field>
        @if (error(); as e) { <p class="error" role="alert"><mat-icon>error</mat-icon>{{ e }}</p> }
      }
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      @if (sent()) {
        <button mat-flat-button mat-dialog-close>Done</button>
      } @else {
        <button mat-button mat-dialog-close [disabled]="working()">Cancel</button>
        <button mat-flat-button (click)="send()" [disabled]="working()">Send</button>
      }
    </mat-dialog-actions>
  `,
  styles: `
    .to { width: 100%; margin-top: 8px; }
    pre { white-space: pre-wrap; overflow-wrap: anywhere; margin: 0; padding: 12px; border-radius: 8px;
      background: var(--mat-sys-surface-container); font: var(--mat-sys-body-medium); }
    .error { display: flex; align-items: center; gap: 8px; color: var(--mat-sys-error); }
  `,
})
export class SendReceiptDialog {
  private readonly dining = inject(DiningService);
  private readonly stay = inject(StayService);
  private readonly folios = inject(FoliosService);
  protected readonly data = inject<SendReceiptData>(MAT_DIALOG_DATA);

  protected readonly guest = this.data.source === 'my-order';
  protected readonly email = this.data.channel === 'EMAIL';
  protected readonly to = signal('');
  protected readonly working = signal(false);
  protected readonly error = signal<string | null>(null);
  protected readonly sent = signal<ReceiptSent | null>(null);
  protected readonly hint = computed(
    () => `Leave blank to use the ${this.email ? 'email' : 'number'} on ${this.guest ? 'your' : "the guest's"} profile`,
  );

  send(): void {
    if (this.working()) {
      return;
    }
    this.working.set(true);
    this.error.set(null);
    this.request(this.to().trim() || null).subscribe({
      next: (sent) => {
        this.working.set(false);
        this.sent.set(sent);
      },
      error: (err: HttpErrorResponse) => {
        this.working.set(false);
        this.error.set(problemMessage(err));
      },
    });
  }

  private request(to: string | null): Observable<ReceiptSent> {
    const { source, id, channel } = this.data;
    switch (source) {
      case 'order': return this.dining.sendReceipt(id, channel, to);
      case 'my-order': return this.stay.sendReceipt(id, channel, to);
      case 'bill': return this.folios.sendBill(id, channel, to);
    }
  }
}
