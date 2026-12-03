import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { ChangeRoomDialog } from './change-room-dialog';
import { Reservation } from '../core/api/models';
import { isoDate } from '../shared/dates';
import { TYPES, room } from '../../testing/rooms';
import { reservation } from '../../testing/reservations';

describe('ChangeRoomDialog', () => {
  let http: HttpTestingController;
  const close = vi.fn();

  async function render(r: Reservation) {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [ChangeRoomDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: r },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(ChangeRoomDialog);
    http.expectOne('/api/v1/room-types').flush(TYPES);
    await fixture.whenStable();
    return fixture;
  }

  it('an in-house guest of 3 is offered only clean rooms of types that fit, for the rest of the stay', async () => {
    const r = reservation({ status: 'CHECKED_IN', adults: 3, roomId: 301 }, -1);
    const fixture = await render(r);

    const calls = http.match((req) => req.url === '/api/v1/reservations/availability');
    // the Gulf View King sleeps 2
    expect(calls.map((c) => c.request.params.get('roomTypeId'))).toEqual(['2', '4']);
    expect(calls[0].request.params.get('checkIn')).toBe(isoDate(new Date()));
    calls[0].flush([room('301', 'VACANT_CLEAN', TYPES[1]), room('302', 'VACANT_DIRTY', TYPES[1]), room('303', 'VACANT_CLEAN', TYPES[1])]);
    calls[1].flush([]);
    await fixture.whenStable();

    const offered = Array.from(fixture.nativeElement.querySelectorAll('mat-radio-button')).map((b) => (b as HTMLElement).textContent!.trim());
    // 301 is the current room, 302 isn't clean, and the penthouse has nothing free
    expect(offered).toEqual(['303']);
  });

  it('moves the guest and closes with the updated reservation', async () => {
    const fixture = await render(reservation());
    http.match((req) => req.url === '/api/v1/reservations/availability').forEach((c) => c.flush([room('105', 'VACANT_DIRTY')]));
    await fixture.whenStable();
    const dialog = fixture.componentInstance as unknown as { roomId: { set: (n: number) => void }; move: () => void };

    dialog.roomId.set(105);
    dialog.move();
    const req = http.expectOne('/api/v1/front-desk/reservations/31/room');
    expect(req.request.body).toEqual({ roomId: 105 });
    req.flush(reservation({ roomNumber: '105' }));

    expect(close).toHaveBeenCalledWith(expect.objectContaining({ roomNumber: '105' }));
  });
});
