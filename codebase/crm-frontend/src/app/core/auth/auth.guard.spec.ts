import { TestBed }              from '@angular/core/testing';
import { Router, UrlTree }      from '@angular/router';
import { signal }               from '@angular/core';
import { authGuard }            from './auth.guard';
import { AuthService }          from './auth.service';

describe('authGuard', () => {
  let mockAuth: Partial<AuthService>;
  let mockRouter: Partial<Router>;
  let loginTree: UrlTree;

  beforeEach(() => {
    loginTree   = {} as UrlTree;
    mockRouter  = { createUrlTree: jasmine.createSpy('createUrlTree').and.returnValue(loginTree) };
    mockAuth    = { isLoggedIn: signal(false) as AuthService['isLoggedIn'] };

    TestBed.configureTestingModule({
      providers: [
        { provide: AuthService, useValue: mockAuth },
        { provide: Router,      useValue: mockRouter },
      ],
    });
  });

  function runGuard(): boolean | UrlTree {
    return TestBed.runInInjectionContext(() => authGuard({} as never, {} as never));
  }

  it('returns true when logged in', () => {
    (mockAuth as { isLoggedIn: ReturnType<typeof signal> }).isLoggedIn = signal(true);
    expect(runGuard()).toBeTrue();
  });

  it('redirects to /login when not logged in', () => {
    (mockAuth as { isLoggedIn: ReturnType<typeof signal> }).isLoggedIn = signal(false);
    const result = runGuard();
    expect(mockRouter.createUrlTree).toHaveBeenCalledWith(['/login']);
    expect(result).toBe(loginTree);
  });
});
