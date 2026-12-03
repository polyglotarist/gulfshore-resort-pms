import { Component, inject } from '@angular/core';
import { MatButtonModule } from '@angular/material/button';
import { MAT_DIALOG_DATA, MatDialogModule } from '@angular/material/dialog';
import { MatIconModule } from '@angular/material/icon';
import { CheckInResponse } from '../core/api/models';

/** Shown after check-in: the key the key-card service issued. */
@Component({
  selector: 'app-key-card-dialog',
  imports: [MatButtonModule, MatDialogModule, MatIconModule],
  template: `
    <h2 mat-dialog-title>Checked in</h2>
    <mat-dialog-content>
      <p>{{ data.reservation.guestName }} is in room <strong>{{ data.reservation.roomNumber }}</strong>.</p>
      <div class="key"><mat-icon>key</mat-icon><code>{{ data.keyCardCode }}</code></div>
      <p class="muted">The room charge is on the folio. The key works until check-out.</p>
    </mat-dialog-content>
    <mat-dialog-actions align="end">
      <button mat-flat-button mat-dialog-close cdkFocusInitial>Done</button>
    </mat-dialog-actions>
  `,
  styles: `
    .key { display: flex; align-items: center; gap: 12px; padding: 12px 16px; border-radius: 12px;
      background: var(--mat-sys-primary-container); color: var(--mat-sys-on-primary-container); font: var(--mat-sys-title-medium); }
    .muted { color: var(--mat-sys-on-surface-variant); }
  `,
})
export class KeyCardDialog {
  protected readonly data = inject<CheckInResponse>(MAT_DIALOG_DATA);
}
