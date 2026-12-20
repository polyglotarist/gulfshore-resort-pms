import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestbedHarnessEnvironment } from '@angular/cdk/testing/testbed';
import { MatButtonHarness } from '@angular/material/button/testing';
import { MAT_DIALOG_DATA, MatDialogRef } from '@angular/material/dialog';
import { MatInputHarness } from '@angular/material/input/testing';
import { SendReceiptData, SendReceiptDialog } from './send-receipt-dialog';

describe('SendReceiptDialog', () => {
  let http: HttpTestingController;

  async function render(data: SendReceiptData) {
    TestBed.configureTestingModule({
      imports: [SendReceiptDialog],
      providers: [
        provideHttpClient(),
        provideHttpClientTesting(),
        { provide: MAT_DIALOG_DATA, useValue: data },
        { provide: MatDialogRef, useValue: { close: vi.fn() } },
      ],
    });
    http = TestBed.inject(HttpTestingController);
    const fixture = TestBed.createComponent(SendReceiptDialog);
    await fixture.whenStable();
    return { fixture, el: fixture.nativeElement as HTMLElement, loader: TestbedHarnessEnvironment.loader(fixture) };
  }

  afterEach(() => http.verify());

  it('staff email it to the address on the profile by leaving the field blank; a simulated send says so', async () => {
    const { fixture, el, loader } = await render({ source: 'order', id: 9, channel: 'EMAIL' });
    expect(el.textContent).toContain("email on the guest's profile");

    await (await loader.getHarness(MatButtonHarness.with({ text: 'Send' }))).click();
    const req = http.expectOne('/api/v1/dining/orders/9/receipt/send');
    expect(req.request.body).toEqual({ channel: 'EMAIL', to: null });
    req.flush({ channel: 'EMAIL', sentTo: 'a•••@example.com', message: 'Total: $31.22', simulated: true });
    await fixture.whenStable();

    expect(el.querySelector('[data-sent]')!.textContent).toContain('nothing was really sent');
    expect(el.querySelector('[data-sent]')!.textContent).toContain('a•••@example.com');
    expect(el.querySelector('[data-message]')!.textContent).toContain('Total: $31.22');
  });

  it('a guest texts their own; a refused number keeps the dialog open to try again', async () => {
    const { fixture, el, loader } = await render({ source: 'my-order', id: 9, channel: 'SMS' });
    const input = await loader.getHarness(MatInputHarness);
    const send = await loader.getHarness(MatButtonHarness.with({ text: 'Send' }));

    await input.setValue('12');
    await send.click();
    http.expectOne('/api/v1/me/orders/9/receipt/send')
      .flush({ detail: 'That is not a valid mobile number' }, { status: 409, statusText: 'Conflict' });
    await fixture.whenStable();
    expect(el.querySelector('[role=alert]')!.textContent).toContain('not a valid mobile number');

    await input.setValue(' 239 555 0142 ');
    await send.click();
    const req = http.expectOne('/api/v1/me/orders/9/receipt/send');
    expect(req.request.body).toEqual({ channel: 'SMS', to: '239 555 0142' });
    req.flush({ channel: 'SMS', sentTo: '••• 0142', message: 'Receipt', simulated: false });
    await fixture.whenStable();

    expect(el.querySelector('[data-sent]')!.textContent).toContain('Sent to ••• 0142');
    expect(el.textContent).not.toContain('nothing was really sent');
  });

  it('the front desk emails a bill', async () => {
    const { el, loader } = await render({ source: 'bill', id: 90, channel: 'EMAIL' });
    expect(el.querySelector('h2')!.textContent).toContain('Email bill');

    await (await loader.getHarness(MatButtonHarness.with({ text: 'Send' }))).click();
    const req = http.expectOne('/api/v1/folios/90/send');
    expect(req.request.body).toEqual({ channel: 'EMAIL', to: null });
    req.flush({ channel: 'EMAIL', sentTo: 'a•••@example.com', message: 'Bill', simulated: true });
  });
});
