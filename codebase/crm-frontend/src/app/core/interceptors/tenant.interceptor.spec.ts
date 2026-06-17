import { TestBed }                                  from '@angular/core/testing';
import { HttpRequest, HttpHandlerFn, HttpResponse } from '@angular/common/http';
import { computed, signal }                         from '@angular/core';
import { of }                                       from 'rxjs';
import { tenantInterceptor }                        from './tenant.interceptor';
import { AuthService }                              from '../auth/auth.service';

describe('tenantInterceptor', () => {
  let mockAuth: Partial<AuthService>;

  function runInterceptor(req: HttpRequest<unknown>, next: HttpHandlerFn) {
    return TestBed.runInInjectionContext(() => tenantInterceptor(req, next));
  }

  beforeEach(() => {
    mockAuth = { tenantSlug: computed(() => '') as AuthService['tenantSlug'] };
    TestBed.configureTestingModule({
      providers: [{ provide: AuthService, useValue: mockAuth }],
    });
  });

  it('does not add header when no tenant slug', (done) => {
    const req = new HttpRequest('GET', '/api/data');
    runInterceptor(req, (r) => {
      expect(r.headers.has('X-Tenant-Slug')).toBeFalse();
      return of(new HttpResponse({ status: 200 }));
    }).subscribe({ complete: done });
  });

  it('adds X-Tenant-Slug header when slug is present', (done) => {
    const _s = signal('acme-corp');
    mockAuth = { tenantSlug: computed(() => _s()) as AuthService['tenantSlug'] };
    TestBed.overrideProvider(AuthService, { useValue: mockAuth });
    const req = new HttpRequest('GET', '/api/data');
    runInterceptor(req, (r) => {
      expect(r.headers.get('X-Tenant-Slug')).toBe('acme-corp');
      return of(new HttpResponse({ status: 200 }));
    }).subscribe({ complete: done });
  });

  it('skips header for /auth/ endpoints even with slug', (done) => {
    const _s = signal('acme-corp');
    mockAuth = { tenantSlug: computed(() => _s()) as AuthService['tenantSlug'] };
    TestBed.overrideProvider(AuthService, { useValue: mockAuth });
    const req = new HttpRequest('GET', '/api/v1/auth/login');
    runInterceptor(req, (r) => {
      expect(r.headers.has('X-Tenant-Slug')).toBeFalse();
      return of(new HttpResponse({ status: 200 }));
    }).subscribe({ complete: done });
  });
});
