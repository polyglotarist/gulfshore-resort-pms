import { Routes } from '@angular/router';
import { authGuard, roleGuard } from './core/auth/auth.guard';
import { rolesFor } from './core/nav';

export const routes: Routes = [
  { path: 'login', title: 'Log in · Gulfshore', loadComponent: () => import('./login/login').then((m) => m.Login) },
  {
    path: '',
    canActivate: [authGuard],
    loadComponent: () => import('./layout/shell').then((m) => m.Shell),
    children: [
      {
        path: '',
        title: 'Dashboard · Gulfshore',
        loadComponent: () => import('./dashboard/dashboard').then((m) => m.Dashboard),
      },
      {
        path: 'availability',
        title: 'Availability · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/availability') },
        loadComponent: () => import('./availability/availability').then((m) => m.Availability),
      },
      {
        path: 'rooms',
        title: 'Rooms · Gulfshore',
        canActivate: [roleGuard],
        data: { roles: rolesFor('/rooms') },
        loadComponent: () => import('./rooms/rooms').then((m) => m.Rooms),
      },
    ],
  },
  { path: '**', redirectTo: '' },
];
