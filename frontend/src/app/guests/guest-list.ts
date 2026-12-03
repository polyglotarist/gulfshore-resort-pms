import { Component, DestroyRef, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { MatButtonModule } from '@angular/material/button';
import { MatCardModule } from '@angular/material/card';
import { MatFormFieldModule } from '@angular/material/form-field';
import { MatIconModule } from '@angular/material/icon';
import { MatInputModule } from '@angular/material/input';
import { MatPaginatorModule, PageEvent } from '@angular/material/paginator';
import { MatProgressBarModule } from '@angular/material/progress-bar';
import { MatTableModule } from '@angular/material/table';
import { Router, RouterLink } from '@angular/router';
import { Subject, catchError, debounceTime, of, switchMap } from 'rxjs';
import { Guest, Page } from '../core/api/models';
import { GuestsService } from '../core/api/guests.service';

@Component({
  selector: 'app-guest-list',
  imports: [
    RouterLink,
    MatButtonModule,
    MatCardModule,
    MatFormFieldModule,
    MatIconModule,
    MatInputModule,
    MatPaginatorModule,
    MatProgressBarModule,
    MatTableModule,
  ],
  templateUrl: './guest-list.html',
  styleUrl: './guests.scss',
})
export class GuestList {
  private readonly api = inject(GuestsService);
  private readonly router = inject(Router);

  protected readonly query = signal('');
  protected readonly pageIndex = signal(0);
  protected readonly pageSize = signal(20);
  protected readonly result = signal<Page<Guest> | null>(null);
  protected readonly loading = signal(false);
  protected readonly columns = ['name', 'email', 'phone', 'nationality'];

  private readonly load$ = new Subject<void>();
  private readonly typing$ = new Subject<void>();

  constructor() {
    const destroyRef = inject(DestroyRef);
    // switchMap drops an older search's answer if a newer one was asked for
    this.load$
      .pipe(
        switchMap(() => {
          this.loading.set(true);
          return this.api.search(this.query(), this.pageIndex(), this.pageSize()).pipe(catchError(() => of(null)));
        }),
        takeUntilDestroyed(destroyRef),
      )
      .subscribe((page) => {
        this.loading.set(false);
        if (page) {
          this.result.set(page);
        }
      });
    this.typing$.pipe(debounceTime(300), takeUntilDestroyed(destroyRef)).subscribe(() => this.load$.next());
    this.load$.next();
  }

  onQuery(value: string): void {
    this.query.set(value);
    this.pageIndex.set(0);
    this.typing$.next();
  }

  onPage(event: PageEvent): void {
    this.pageIndex.set(event.pageIndex);
    this.pageSize.set(event.pageSize);
    this.load$.next();
  }

  open(guest: Guest): void {
    this.router.navigate(['/guests', guest.id]);
  }
}
