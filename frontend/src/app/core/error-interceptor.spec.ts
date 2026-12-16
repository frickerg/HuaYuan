import { HttpClient, provideHttpClient, withInterceptors } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { errorInterceptor } from './error-interceptor';
import { Notifier } from './notifier';

describe('errorInterceptor', () => {
  let http: HttpClient;
  let backend: HttpTestingController;
  let notifier: Notifier;

  beforeEach(() => {
    TestBed.configureTestingModule({
      providers: [provideHttpClient(withInterceptors([errorInterceptor])), provideHttpClientTesting()],
    });
    http = TestBed.inject(HttpClient);
    backend = TestBed.inject(HttpTestingController);
    notifier = TestBed.inject(Notifier);
  });

  function fail(status: number, body: object | null = null) {
    let caller = false;
    http.get('/api/x').subscribe({ error: () => (caller = true) });
    backend.expectOne('/api/x').flush(body, { status, statusText: 'x' });
    return caller;
  }

  it('says the server is unreachable when the proxy cannot connect', () => {
    expect(fail(504)).toBe(true);
    expect(notifier.message()).toContain("Can't reach");
  });

  it('shows the problem detail of a 400', () => {
    fail(400, { detail: 'Unknown card' });
    expect(notifier.message()).toBe('Unknown card');
  });

  it('stays quiet on a 404, which pages handle themselves', () => {
    fail(404);
    expect(notifier.message()).toBeNull();
  });
});
