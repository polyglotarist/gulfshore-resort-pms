import { CurrencyPipe, DatePipe } from '@angular/common';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatDialog } from '@angular/material/dialog';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatSelectModule } from '@angular/material/select';
import { MatSnackBar } from '@angular/material/snack-bar';
import { MatTabsModule } from '@angular/material/tabs';
import { Router } from '@angular/router';
import { filter, interval } from 'rxjs';
import { InHouseGuest, MenuItem, OrderStatus, RoomServiceOrder, TableBooking } from '../core/api/models';
import { DiningService } from '../core/api/dining.service';
import { AuthService } from '../core/auth/auth.service';
import { addDays, isoDate } from '../shared/dates';
import { DeliverDialog } from './deliver-dialog';
import { SETTLEMENT_LABELS, SEATINGS, basketLines, basketTotal, byCategory, minutesSince, reservedAt } from './dining-logic';

@Component({
  selector: 'app-dining',
  imports: [CurrencyPipe, DatePipe, FormsModule, MatButtonModule, MatCardModule, MatFormFieldModule, MatIconModule, MatInputModule,
    MatProgressBarModule, MatSelectModule, MatTabsModule],
  templateUrl: './dining.html',
  styleUrl: './dining.scss',
})
export class Dining {
  private readonly api = inject(DiningService);
  private readonly snackBar = inject(MatSnackBar);
  private readonly auth = inject(AuthService);
  private readonly dialog = inject(MatDialog);
  private readonly router = inject(Router);

  /** Same rules as the API: the kitchen moves orders; front desk and kitchen take them; concierge books tables. */
  protected readonly canCook = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'FNB_STAFF']);
  protected readonly canOrder = this.auth.hasAnyRole(['ADMIN', 'MANAGER', 'RECEPTIONIST', 'FNB_STAFF']);

  // Kitchen
  protected readonly orders = signal<RoomServiceOrder[]>([]);
  protected readonly placed = computed(() => this.orders().filter((o) => o.status === 'PLACED'));
  protected readonly preparing = computed(() => this.orders().filter((o) => o.status === 'PREPARING'));
  protected readonly busy = signal<number | null>(null);
  protected readonly loading = signal(false);
  protected readonly now = signal(Date.now());

  // Room service order
  protected readonly menu = signal<MenuItem[]>([]);
  protected readonly courses = computed(() => byCategory(this.menu()));
  protected readonly guests = signal<InHouseGuest[]>([]);
  protected readonly quantities = signal<Record<number, number>>({});
  protected readonly total = computed(() => basketTotal(this.menu(), this.quantities()));
  protected readonly itemCount = computed(() => Object.values(this.quantities()).reduce((n, q) => n + q, 0));
  protected reservationId: number | null = null;
  protected orderNotes = '';
  protected readonly placing = signal(false);

  // Tables
  protected readonly today = addDays(new Date(), 0);
  protected readonly day = signal(this.today);
  protected readonly bookings = signal<TableBooking[]>([]);
  protected readonly seatings = SEATINGS;
  protected readonly isToday = computed(() => isoDate(this.day()) === isoDate(this.today));
  protected tableName = '';
  protected tableParty = 2;
  protected tableTime = '19:00';
  protected tableNotes = '';
  protected readonly booking = signal(false);

  constructor() {
    if (this.canCook) {
      this.loadOrders();
      // the queue changes while the screen is open in the kitchen
      interval(30_000).pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe(() => {
        this.now.set(Date.now());
        this.loadOrders(false);
      });
    }
    if (this.canOrder) {
      this.api.menu().subscribe((items) => this.menu.set(items));
      this.api.inHouse().subscribe((guests) => this.guests.set(guests));
    }
    this.loadTables();
  }

  // ---- kitchen ----

  loadOrders(showProgress = true): void {
    if (showProgress) this.loading.set(true);
    this.api.openOrders().subscribe({
      next: (orders) => { this.orders.set(orders); this.loading.set(false); },
      error: () => this.loading.set(false),
    });
  }

  waited(order: RoomServiceOrder): number {
    return minutesSince(order.placedAt, this.now());
  }

  move(order: RoomServiceOrder, status: OrderStatus): void {
    this.busy.set(order.id);
    this.api.setStatus(order.id, status).subscribe({
      next: (updated) => {
        this.busy.set(null);
        // delivered and cancelled orders leave the queue
        this.orders.update((list) => list.map((o) => (o.id === updated.id ? updated : o))
          .filter((o) => o.status === 'PLACED' || o.status === 'PREPARING'));
        const message = status === 'CANCELLED' ? `Room ${order.roomNumber} order cancelled` : `Room ${order.roomNumber} in preparation`;
        this.snackBar.open(message, undefined, { duration: 3000 });
      },
      error: () => this.busy.set(null),
    });
  }

  /** Delivered: how it's paid is chosen at the door, then the receipt is a click away. */
  deliver(order: RoomServiceOrder): void {
    this.dialog.open<DeliverDialog, RoomServiceOrder, RoomServiceOrder>(DeliverDialog, { data: order, width: '440px' })
      .afterClosed().pipe(filter((delivered): delivered is RoomServiceOrder => !!delivered))
      .subscribe((delivered) => {
        this.orders.update((list) => list.filter((o) => o.id !== delivered.id));
        const how = SETTLEMENT_LABELS[delivered.settlement ?? 'ROOM_CHARGE'].toLowerCase();
        this.snackBar.open(`Room ${delivered.roomNumber} delivered, ${how}`, 'Receipt', { duration: 6000 })
          .onAction().subscribe(() => this.router.navigate(['/receipts/orders', delivered.id]));
      });
  }

  // ---- room service order ----

  qty(item: MenuItem): number {
    return this.quantities()[item.id] ?? 0;
  }

  change(item: MenuItem, delta: number): void {
    this.quantities.update((q) => {
      const next = Math.min(20, Math.max(0, (q[item.id] ?? 0) + delta));
      const copy = { ...q };
      if (next === 0) delete copy[item.id]; else copy[item.id] = next;
      return copy;
    });
  }

  /** Why Send to kitchen is off, said next to it; null when the order can go. */
  orderBlocker(): string | null {
    if (this.reservationId === null) {
      return "Choose the guest's room at the top first";
    }
    return this.itemCount() === 0 ? 'Add at least one item' : null;
  }

  placeOrder(): void {
    if (this.reservationId === null || this.itemCount() === 0) return;
    const lines = basketLines(this.quantities());
    this.placing.set(true);
    this.api.placeOrder(this.reservationId, lines, this.orderNotes.trim() || null).subscribe({
      next: (order) => {
        this.placing.set(false);
        this.quantities.set({});
        this.orderNotes = '';
        this.reservationId = null;
        this.snackBar.open(`Order for room ${order.roomNumber} sent to the kitchen`, undefined, { duration: 4000 });
        if (this.canCook) this.loadOrders(false);
      },
      error: () => this.placing.set(false),
    });
  }

  // ---- tables ----

  loadTables(): void {
    this.api.tables(isoDate(this.day())).subscribe((list) => this.bookings.set([...list].sort((a, b) => a.reservedAt.localeCompare(b.reservedAt))));
  }

  shift(days: number): void {
    this.day.set(addDays(this.day(), days));
    this.loadTables();
  }

  goToday(): void {
    this.day.set(this.today);
    this.loadTables();
  }

  bookTable(): void {
    if (!this.tableName.trim()) return;
    this.booking.set(true);
    this.api.bookTable(this.tableName.trim(), this.tableParty, reservedAt(isoDate(this.day()), this.tableTime), this.tableNotes.trim() || null)
      .subscribe({
        next: (b) => {
          this.booking.set(false);
          this.tableName = '';
          this.tableNotes = '';
          this.snackBar.open(`Table for ${b.partySize} booked`, undefined, { duration: 3000 });
          this.loadTables();
        },
        error: () => this.booking.set(false),
      });
  }
}
