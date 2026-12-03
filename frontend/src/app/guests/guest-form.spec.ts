import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { Router, provideRouter } from '@angular/router';
import { GuestForm } from './guest-form';
import { guest } from '../../testing/reservations';

describe('GuestForm', () => {
  let http: HttpTestingController;
  let navigate: ReturnType<typeof vi.fn>;

  async function render(inputs: { id?: string; returnTo?: string } = {}) {
    TestBed.configureTestingModule({ imports: [GuestForm], providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()] });
    http = TestBed.inject(HttpTestingController);
    navigate = vi.spyOn(TestBed.inject(Router), 'navigate').mockResolvedValue(true) as unknown as ReturnType<typeof vi.fn>;
    const fixture = TestBed.createComponent(GuestForm);
    for (const [key, value] of Object.entries(inputs)) {
      fixture.componentRef.setInput(key, value);
    }
    await fixture.whenStable();
    return fixture;
  }

  type Form = { form: { patchValue: (v: object) => void; getRawValue: () => Record<string, unknown> }; save: () => void };

  it('creates a guest, sending blanks as null and the country in capitals', async () => {
    const component = (await render()).componentInstance as unknown as Form;

    component.form.patchValue({ firstName: ' Ben ', lastName: 'Okafor', email: 'ben@example.com', nationality: 'ng' });
    component.save();
    const req = http.expectOne('/api/v1/guests');

    expect(req.request.method).toBe('POST');
    expect(req.request.body).toEqual({
      firstName: 'Ben', lastName: 'Okafor', email: 'ben@example.com', phone: null, nationality: 'NG',
      dateOfBirth: null, vip: false, preferredPillow: null, allergies: null, specialRequests: null,
    });
    req.flush(guest({ id: 9, firstName: 'Ben', lastName: 'Okafor' }));
    expect(navigate).toHaveBeenCalledWith(['/guests', 9]);
  });

  it('goes on to the booking screen when it was opened from there', async () => {
    const component = (await render({ returnTo: 'book' })).componentInstance as unknown as Form;

    component.form.patchValue({ firstName: 'Ben', lastName: 'Okafor', email: 'ben@example.com' });
    component.save();
    http.expectOne('/api/v1/guests').flush(guest({ id: 9 }));

    expect(navigate).toHaveBeenCalledWith(['/book'], { queryParams: { guestId: 9 } });
  });

  it('edits: loads the guest, then saves with PUT', async () => {
    const fixture = await render({ id: '7' });
    http.expectOne('/api/v1/guests/7').flush(guest());
    await fixture.whenStable();
    const component = fixture.componentInstance as unknown as Form;
    expect(component.form.getRawValue()['allergies']).toBe('Shellfish');

    component.form.patchValue({ allergies: '' });
    component.save();
    const req = http.expectOne('/api/v1/guests/7');

    expect(req.request.method).toBe('PUT');
    expect(req.request.body.allergies).toBeNull();
  });

  it('does not call the API with an invalid email or country code', async () => {
    const component = (await render()).componentInstance as unknown as Form;

    component.form.patchValue({ firstName: 'Ben', lastName: 'Okafor', email: 'not-an-email', nationality: 'USA' });
    component.save();

    http.expectNone('/api/v1/guests');
  });
});
