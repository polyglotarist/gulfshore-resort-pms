import { CurrencyPipe, DatePipe } from '@angular/common';
import { HttpErrorResponse } from '@angular/common/http';
import { Component, DestroyRef, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatProgressSpinnerModule } from '@angular/material/progress-spinner';
import { MatSnackBar } from '@angular/material/snack-bar';
import { interval } from 'rxjs';
import { MenuItem, OrderStatus, Reservation, RoomServiceOrder } from '../core/api/models';
import { problemMessage } from '../core/api/problem';
import { StayService } from '../core/api/stay.service';
import { ORDER_STATUS, SETTLEMENT_LABELS, basketLines, basketTotal, byCategory } from '../dining/dining-logic';
import { taxOn } from '../shared/tax';

const STEPS: OrderStatus[] = ['PLACED', 'PREPARING', 'DELIVERED'];

/**
 * /stay/room-service: a checked-in guest orders to their room and follows the order until it arrives,
 * then opens the receipt. Orders refresh every 30 seconds.
 */
@Component({
  selector: 'app-room-service',
  imports: [CurrencyPipe, DatePipe, FormsModule, RouterLink, MatButtonModule, MatCardModule, MatFormFieldModule, MatIconModule,
    MatInputModule, MatProgressSpinnerModule],
  templateUrl: './room-service.html',
  styleUrl: './room-service.scss',
})
export class RoomService {
  private readonly api = inject(StayService);
  private readonly snackBar = inject(MatSnackBar);

  /** undefined while loading; null when the guest isn't checked in anywhere. */
  protected readonly stay = signal<Reservation | null | undefined>(undefined);
  protected readonly problem = signal<string | null>(null);

  protected readonly menu = signal<MenuItem[]>([]);
  protected readonly courses = computed(() => byCategory(this.menu()));
  protected readonly quantities = signal<Record<number, number>>({});
  protected readonly subtotal = computed(() => basketTotal(this.menu(), this.quantities()));
  protected readonly tax = computed(() => taxOn(this.subtotal()));
  protected readonly itemCount = computed(() => Object.values(this.quantities()).reduce((n, q) => n + q, 0));
  protected readonly basket = computed(() => this.menu().filter((item) => this.qty(item) > 0));
  protected notes = '';
  protected readonly placing = signal(false);

  /** This stay's orders, newest first. */
  protected readonly orders = signal<RoomServiceOrder[]>([]);
  protected readonly steps = STEPS;
  protected readonly status = ORDER_STATUS;
  protected readonly settlement = SETTLEMENT_LABELS;

  constructor() {
    this.api.currentStay().subscribe({
      next: (stay) => {
        this.stay.set(stay);
        this.api.menu().subscribe((items) => this.menu.set(items));
        this.loadOrders();
      },
      error: (err: HttpErrorResponse) => {
        this.stay.set(null);
        if (err.status !== 404) this.problem.set(problemMessage(err));
      },
    });
    interval(30_000).pipe(takeUntilDestroyed(inject(DestroyRef))).subscribe(() => {
      if (this.stay()) this.loadOrders();
    });
  }

  loadOrders(): void {
    const stayId = this.stay()?.id;
    this.api.myOrders().subscribe((list) => this.orders.set(list.filter((o) => o.reservationId === stayId)));
  }

  qty(item: MenuItem): number {
    return this.quantities()[item.id] ?? 0;
  }

  change(item: MenuItem, delta: number): void {
    this.quantities.update((q) => ({ ...q, [item.id]: Math.min(20, Math.max(0, (q[item.id] ?? 0) + delta)) }));
  }

  /** How far along an order is: 0 sent, 1 preparing, 2 delivered. */
  step(order: RoomServiceOrder): number {
    return STEPS.indexOf(order.status);
  }

  placeOrder(): void {
    if (this.itemCount() === 0) return;
    this.placing.set(true);
    this.api.order(basketLines(this.quantities()), this.notes.trim() || null).subscribe({
      next: (order) => {
        this.placing.set(false);
        this.quantities.set({});
        this.notes = '';
        this.orders.update((list) => [order, ...list]);
        this.snackBar.open('Order sent to the kitchen', undefined, { duration: 4000 });
      },
      error: () => this.placing.set(false),
    });
  }
}
