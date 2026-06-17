import { ApplicationConfig, importProvidersFrom } from '@angular/core';
import { provideRouter }        from '@angular/router';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { provideAnimations }    from '@angular/platform-browser/animations';
import { MatDialogModule }      from '@angular/material/dialog';
import { routes }               from './app.routes';
import { authInterceptor }      from './core/interceptors/auth.interceptor';
import { tenantInterceptor }    from './core/interceptors/tenant.interceptor';

export const appConfig: ApplicationConfig = {
  providers: [
    provideRouter(routes),
    provideHttpClient(withInterceptors([authInterceptor, tenantInterceptor])),
    provideAnimations(),
    importProvidersFrom(MatDialogModule),
  ]
};
