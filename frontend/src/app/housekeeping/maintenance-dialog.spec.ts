import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MaintenanceDialog } from './maintenance-dialog';
import { page, room } from '../../testing/rooms';
import { task } from '../../testing/tasks';

describe('MaintenanceDialog', () => {
  const close = vi.fn();
  let http: HttpTestingController;

  async function render(data: unknown) {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [MaintenanceDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(MaintenanceDialog);
    await fixture.whenStable();
    return fixture;
  }

  type Dialog = { form: { patchValue: (v: object) => void }; send: () => void };

  it('reports for the given room without asking which one', async () => {
    const fixture = await render({ room: room('412', 'OCCUPIED') });
    const dialog = fixture.componentInstance as unknown as Dialog;

    http.expectNone((r) => r.url === '/api/v1/rooms');
    dialog.form.patchValue({ notes: '  AC dripping  ' });
    dialog.send();
    const req = http.expectOne('/api/v1/housekeeping/maintenance');
    expect(req.request.body).toEqual({ roomId: 412, notes: 'AC dripping' });
    req.flush(task(9, '412', { type: 'MAINTENANCE' }));

    expect(close).toHaveBeenCalledWith(expect.objectContaining({ roomNumber: '412' }));
  });

  it('lets the user pick a room when none was given, and needs a description', async () => {
    const fixture = await render(null);
    http.expectOne((r) => r.url === '/api/v1/rooms').flush(page([room('101', 'VACANT_CLEAN')]));
    const dialog = fixture.componentInstance as unknown as Dialog;

    dialog.form.patchValue({ roomId: 101 });
    dialog.send();
    http.expectNone('/api/v1/housekeeping/maintenance');

    dialog.form.patchValue({ notes: 'Shower drain slow' });
    dialog.send();
    expect(http.expectOne('/api/v1/housekeeping/maintenance').request.body).toEqual({ roomId: 101, notes: 'Shower drain slow' });
  });
});
