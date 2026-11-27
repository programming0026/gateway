import { Routes } from '@angular/router';
import { adminGuard, authGuard, guestGuard } from './core/auth-guard';
import { RESOURCE_LIST } from './features/crud/resources';

const TITLE_SUFFIX = 'Gateway Admin';

export const routes: Routes = [
  {
    path: 'login',
    canActivate: [guestGuard],
    title: `Sign in · ${TITLE_SUFFIX}`,
    loadComponent: () => import('./features/login/login').then((m) => m.Login),
  },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./features/shell/shell').then((m) => m.Shell),
    children: [
      {
        path: '',
        pathMatch: 'full',
        title: `Overview · ${TITLE_SUFFIX}`,
        loadComponent: () => import('./features/overview/overview').then((m) => m.Overview),
      },
      {
        path: 'jwt-generator',
        title: `JWT generator · ${TITLE_SUFFIX}`,
        loadComponent: () => import('./features/tools/jwt-generator').then((m) => m.JwtGenerator),
      },
      // One page per resource, all of them served by the generic CRUD page
      ...RESOURCE_LIST.map((resource) => ({
        path: resource.key,
        title: `${resource.title} · ${TITLE_SUFFIX}`,
        data: { resource: resource.key },
        canActivate: resource.adminOnly ? [adminGuard] : [],
        loadComponent: () => import('./features/crud/crud-page').then((m) => m.CrudPage),
      })),
    ],
  },
  { path: '**', redirectTo: '' },
];
