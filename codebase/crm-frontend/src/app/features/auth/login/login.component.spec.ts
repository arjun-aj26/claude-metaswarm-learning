import { ComponentFixture, TestBed, fakeAsync, tick } from '@angular/core/testing';
import { Router }                                     from '@angular/router';
import { of, throwError }                            from 'rxjs';
import { LoginComponent }                            from './login.component';
import { AuthService }                               from '../../../core/auth/auth.service';
import { NoopAnimationsModule }                      from '@angular/platform-browser/animations';

describe('LoginComponent', () => {
  let fixture: ComponentFixture<LoginComponent>;
  let component: LoginComponent;
  let mockAuth: jasmine.SpyObj<AuthService>;
  let mockRouter: jasmine.SpyObj<Router>;

  beforeEach(async () => {
    mockAuth   = jasmine.createSpyObj('AuthService', ['login']);
    mockRouter = jasmine.createSpyObj('Router', ['navigate']);

    await TestBed.configureTestingModule({
      imports: [LoginComponent, NoopAnimationsModule],
      providers: [
        { provide: AuthService, useValue: mockAuth },
        { provide: Router,      useValue: mockRouter },
      ],
    }).compileComponents();

    fixture   = TestBed.createComponent(LoginComponent);
    component = fixture.componentInstance;
    fixture.detectChanges();
  });

  it('creates the component', () => {
    expect(component).toBeTruthy();
  });

  it('does not submit when email is empty', () => {
    component.email    = '';
    component.password = 'pass';
    component.submit();
    expect(mockAuth.login).not.toHaveBeenCalled();
  });

  it('does not submit when password is empty', () => {
    component.email    = 'user@test.com';
    component.password = '';
    component.submit();
    expect(mockAuth.login).not.toHaveBeenCalled();
  });

  it('calls auth.login with correct payload', fakeAsync(() => {
    mockAuth.login.and.returnValue(of({
      accessToken: 'tok', refreshToken: 'ref', expiresIn: 3600, tokenType: 'Bearer'
    }));
    component.email      = 'user@test.com';
    component.password   = 'secret';
    component.tenantSlug = 'acme';
    component.submit();
    tick();
    expect(mockAuth.login).toHaveBeenCalledWith({
      email: 'user@test.com', password: 'secret', tenantSlug: 'acme'
    });
  }));

  it('navigates to / on successful login', fakeAsync(() => {
    mockAuth.login.and.returnValue(of({
      accessToken: 'tok', refreshToken: 'ref', expiresIn: 3600, tokenType: 'Bearer'
    }));
    component.email = component.password = component.tenantSlug = 'x';
    component.submit();
    tick();
    expect(mockRouter.navigate).toHaveBeenCalledWith(['/']);
  }));

  it('sets error signal on login failure', fakeAsync(() => {
    mockAuth.login.and.returnValue(throwError(() => ({ error: { message: 'Bad credentials' } })));
    component.email = component.password = component.tenantSlug = 'x';
    component.submit();
    tick();
    expect(component.error()).toBe('Bad credentials');
    expect(component.loading()).toBeFalse();
  }));

  it('uses fallback error message when error has no message field', fakeAsync(() => {
    mockAuth.login.and.returnValue(throwError(() => ({})));
    component.email = component.password = component.tenantSlug = 'x';
    component.submit();
    tick();
    expect(component.error()).toBe('Invalid credentials. Please try again.');
  }));
});
