import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { AddRoomDialog } from './add-room-dialog';
import { TYPES, room } from '../../testing/rooms';

describe('AddRoomDialog', () => {
  const close = vi.fn();
  let http: HttpTestingController;

  async function render() {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [AddRoomDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: TYPES },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(AddRoomDialog);
    await fixture.whenStable();
    return fixture;
  }

  type Form = { form: { setValue: (v: object) => void }; save: () => void };

  it('creates the room and closes with it', async () => {
    const dialog = (await render()).componentInstance as unknown as Form;

    dialog.form.setValue({ number: ' 916 ', floor: 9, roomTypeId: 4, viewType: 'GULF' });
    dialog.save();
    const req = http.expectOne('/api/v1/rooms');
    expect(req.request.body).toEqual({ number: '916', floor: 9, roomTypeId: 4, viewType: 'GULF' });
    req.flush(room('916', 'VACANT_CLEAN', TYPES[2]));

    expect(close).toHaveBeenCalledWith(expect.objectContaining({ number: '916' }));
  });

  it('needs a number and a type before calling the API', async () => {
    const dialog = (await render()).componentInstance as unknown as Form;

    dialog.save();

    http.expectNone('/api/v1/rooms');
  });

  it('stays open when the API refuses (e.g. the number exists)', async () => {
    const dialog = (await render()).componentInstance as unknown as Form;

    dialog.form.setValue({ number: '101', floor: 1, roomTypeId: 1, viewType: 'GULF' });
    dialog.save();
    http.expectOne('/api/v1/rooms').flush({ detail: 'Room 101 already exists' }, { status: 409, statusText: 'Conflict' });

    expect(close).not.toHaveBeenCalled();
  });
});
