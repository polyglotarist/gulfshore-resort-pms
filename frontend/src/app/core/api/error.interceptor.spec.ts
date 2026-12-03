import { TestBed } from '@angular/core/testing';
import { HttpClient, HttpContext, HttpErrorResponse, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { MatSnackBar } from '@angular/material/snack-bar';
import { errorInterceptor } from './error.interceptor';
import { SILENT } from './http-context';
import { problemMessage } from './problem';

describe('problemMessage', () => {
  it('prefers the first field error, then detail, then title', () => {
    expect(problemMessage(new HttpErrorResponse({ status: 400, error: { detail: 'x', fieldErrors: { email: 'must be a well-formed email address' } } })))
      .toBe('email: must be a well-formed email address');
    expect(problemMessage(new HttpErrorResponse({ status: 409, error: { title: 'Business rule violated', detail: 'Room 412 is not ready' } })))
      .toBe('Room 412 is not ready');
    expect(problemMessage(new HttpErrorResponse({ status: 500, error: null }))).toBe('Request failed (500)');
  });

  it('explains a network failure', () => {
    expect(problemMessage(new HttpErrorResponse({ status: 0 }))).toContain("Can't reach");
  });
});

describe('errorInterceptor', () => {
  const open = vi.fn();
  let http: HttpClient;
  let backend: HttpTestingController;

  beforeEach(() => {
    open.mockReset();
    TestBed.configureTestingModule({
      providers: [
        { provide: MatSnackBar, useValue: { open } },
        provideHttpClient(withInterceptors([errorInterceptor])),
        provideHttpClientTesting(),
      ],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
  });

  it("shows the API's message", () => {
    http.post('/api/v1/front-desk/check-in/5', {}).subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/front-desk/check-in/5')
      .flush({ detail: 'Room 412 is not ready (VACANT_DIRTY)' }, { status: 409, statusText: 'Conflict' });

    expect(open).toHaveBeenCalledWith('Room 412 is not ready (VACANT_DIRTY)', 'Dismiss', { duration: 6000 });
  });

  it('stays quiet for SILENT requests and for 401', () => {
    http.get('/api/v1/a', { context: new HttpContext().set(SILENT, true) }).subscribe({ error: () => undefined });
    http.get('/api/v1/b').subscribe({ error: () => undefined });
    backend.expectOne('/api/v1/a').flush(null, { status: 409, statusText: 'Conflict' });
    backend.expectOne('/api/v1/b').flush(null, { status: 401, statusText: 'Unauthorized' });

    expect(open).not.toHaveBeenCalled();
  });
});
