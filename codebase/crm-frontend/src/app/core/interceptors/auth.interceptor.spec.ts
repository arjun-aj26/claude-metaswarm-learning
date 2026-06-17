import { TestBed }                                    from '@angular/core/testing';
import { HttpRequest, HttpHandlerFn, HttpResponse }   from '@angular/common/http';
import { signal }                                     from '@angular/core';
import { of, throwError }                             from 'rxjs';
import { authInterceptor }                            from './auth.interceptor';
import { AuthService }                                from '../auth/auth.service';

describe('authInterceptor', () => {
  let mockAuth: Partial<AuthService>;

  function makeNext(response = new HttpResponse({ status: 200 })): HttpHandlerFn {
    return (_req) => of(response);
  }

  function runInterceptor(req: HttpRequest<unknown>, next: HttpHandlerFn) {
    return TestBed.runInInjectionContext(() => authInterceptor(req, next));
  }

  beforeEach(() => {
    mockAuth = {
      token:         signal(null)         as AuthService['token'],
      isLoggedIn:    signal(false)        as AuthService['isLoggedIn'],
      refreshToken:  jasmine.createSpy('refreshToken').and.returnValue(of({ accessToken: 'new', refreshToken: 'r', expiresIn: 3600, tokenType: 'Bearer' })),
      logout:        jasmine.createSpy('logout'),
    };
    TestBed.configureTestingModule({
      providers: [{ provide: AuthService, useValue: mockAuth }],
    });
  });

  it('passes request without Authorization header when no token', (done) => {
    const req = new HttpRequest('GET', '/api/data');
    runInterceptor(req, (r) => {
      expect(r.headers.has('Authorization')).toBeFalse();
      return of(new HttpResponse({ status: 200 }));
    }).subscribe({ complete: done });
  });

  it('adds Bearer token when token is present', (done) => {
    (mockAuth as { token: ReturnType<typeof signal> }).token = signal('my-token');
    const req = new HttpRequest('GET', '/api/data');
    runInterceptor(req, (r) => {
      expect(r.headers.get('Authorization')).toBe('Bearer my-token');
      return of(new HttpResponse({ status: 200 }));
    }).subscribe({ complete: done });
  });

  it('calls logout and rethrows on 401 refresh failure', (done) => {
    (mockAuth as { token: ReturnType<typeof signal> }).token = signal('expired');
    (mockAuth.refreshToken as jasmine.Spy).and.returnValue(throwError(() => new Error('refresh failed')));
    const req = new HttpRequest('GET', '/api/data');
    const next401: HttpHandlerFn = () => throwError(() => ({ status: 401 }));
    runInterceptor(req, next401).subscribe({
      error: () => {
        expect(mockAuth.logout).toHaveBeenCalled();
        done();
      },
    });
  });
});
