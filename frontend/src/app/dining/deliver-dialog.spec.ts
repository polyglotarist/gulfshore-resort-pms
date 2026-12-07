import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MatRadioGroupHarness } from '@angular/material/radio/testing';
import { MatSelectHarness } from '@angular/material/select/testing';
import { DeliverDialog } from './deliver-dialog';
import { order } from '../../testing/orders';

describe('DeliverDialog', () => {
  const close = vi.fn();
  let http: HttpTestingController;

  async function render() {
    close.mockReset();
    TestBed.configureTestingModule({
      imports: [DeliverDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        // two pies: 28.00 + 3.22 tax
        { provide: MAT_DIALOG_DATA, useValue: order(9, 'PREPARING', '412', { total: 28 }) },
        { provide: MatDialogRef, useValue: { close } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(DeliverDialog);
    await fixture.whenStable();
    return { fixture, loader: TestbedHarnessEnvironment.loader(fixture) };
  }

  afterEach(() => http.verify());

  it('shows the total with tax and charges the room by default', async () => {
    const { fixture, loader } = await render();
    expect(fixture.nativeElement.querySelector('[data-total]').textContent).toContain('$31.22');

    await (await loader.getHarness(MatButtonHarness.with({ text: 'Deliver, charge room' }))).click();
    const req = http.expectOne('/api/v1/dining/orders/9/deliver');
    expect(req.request.body).toEqual({ settlement: 'ROOM_CHARGE', cardToken: null });
    req.flush(order(9, 'DELIVERED', '412', { settlement: 'ROOM_CHARGE' }));

    expect(close).toHaveBeenCalledWith(expect.objectContaining({ status: 'DELIVERED' }));
  });

  it('a declined card keeps the dialog open; cash then works', async () => {
    const { fixture, loader } = await render();
    const how = await loader.getHarness(MatRadioGroupHarness);
    await how.checkRadioButton({ label: /Card at the door/ });
    await (await loader.getHarness(MatSelectHarness)).clickOptions({ text: /declines/ });

    await (await loader.getHarness(MatButtonHarness.with({ text: 'Take payment & deliver' }))).click();
    const declined = http.expectOne('/api/v1/dining/orders/9/deliver');
    expect(declined.request.body).toEqual({ settlement: 'CARD', cardToken: 'tok_decline' });
    declined.flush({ detail: 'Card declined by issuer' }, { status: 402, statusText: 'Payment Required' });
    await fixture.whenStable();

    expect(close).not.toHaveBeenCalled();
    expect(fixture.nativeElement.querySelector('[role=alert]').textContent).toContain('Card declined by issuer. Nothing was charged');

    await how.checkRadioButton({ label: /Cash at the door/ });
    await (await loader.getHarness(MatButtonHarness.with({ text: 'Take payment & deliver' }))).click();
    const cash = http.expectOne('/api/v1/dining/orders/9/deliver');
    expect(cash.request.body).toEqual({ settlement: 'CASH', cardToken: null });
    cash.flush(order(9, 'DELIVERED', '412', { settlement: 'CASH' }));
    expect(close).toHaveBeenCalled();
  });
});
