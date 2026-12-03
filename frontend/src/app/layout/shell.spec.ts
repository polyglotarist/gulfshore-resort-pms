import { TestBed } from '@angular/core/testing';
import { provideHttpClient } from '@angular/common/http';
import { Router, provideRouter } from '@angular/router';
import { Shell } from './shell';
import { fakeToken } from '../../testing/tokens';

describe('Shell', () => {
  async function render(token: string) {
    sessionStorage.setItem('gulfshore.token', token);
    TestBed.configureTestingModule({ imports: [Shell], providers: [provideRouter([]), provideHttpClient()] });
    const fixture = TestBed.createComponent(Shell);
    await fixture.whenStable();
    return fixture;
  }

  afterEach(() => sessionStorage.clear());

  it('shows who is logged in and the menu for their role', async () => {
    const el: HTMLElement = (await render(fakeToken('FNB_STAFF'))).nativeElement;

    expect(el.querySelector('.who')!.textContent).toContain('fnb_staff@gulfshore.test');
    expect(el.querySelector('.who')!.textContent).toContain('F&B staff');
    expect(el.querySelector('mat-nav-list')!.textContent).toContain('Dashboard');
  });

  it('logs out and returns to the login page', async () => {
    const fixture = await render(fakeToken('MANAGER'));
    const navigate = vi.spyOn(TestBed.inject(Router), 'navigateByUrl').mockResolvedValue(true);

    (fixture.nativeElement.querySelector('button[aria-label="Log out"]') as HTMLButtonElement).click();

    expect(sessionStorage.getItem('gulfshore.token')).toBeNull();
    expect(navigate).toHaveBeenCalledWith('/login');
  });
});
