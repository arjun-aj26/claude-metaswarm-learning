import { HttpInterceptorFn } from '@angular/common/http';
import { inject }            from '@angular/core';
import { AuthService }       from '../auth/auth.service';

export const tenantInterceptor: HttpInterceptorFn = (req, next) => {
  const auth = inject(AuthService);
  const slug = auth.tenantSlug();

  if (!slug || req.url.includes('/auth/')) return next(req);

  return next(req.clone({
    setHeaders: { 'X-Tenant-Slug': slug }
  }));
};
