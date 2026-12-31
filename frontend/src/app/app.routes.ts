import { Routes } from '@angular/router';
import { adminGuard } from './core/auth/admin.guard';
import { authGuard } from './core/auth/auth.guard';
import { staffGuard } from './core/auth/staff.guard';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./features/calendar/week-calendar').then((m) => m.WeekCalendar),
  },
  {
    path: 'login',
    loadComponent: () => import('./features/auth/login').then((m) => m.Login),
  },
  {
    path: 'register',
    loadComponent: () => import('./features/auth/register').then((m) => m.Register),
  },
  {
    path: 'account',
    canActivate: [authGuard],
    loadComponent: () => import('./features/account/account').then((m) => m.Account),
  },
  {
    path: 'agenda',
    canActivate: [staffGuard],
    loadComponent: () => import('./features/agenda/agenda').then((m) => m.Agenda),
  },
  {
    path: 'bookings',
    canActivate: [authGuard],
    loadComponent: () => import('./features/my-bookings/my-bookings').then((m) => m.MyBookings),
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./features/admin/admin').then((m) => m.Admin),
  },
  {
    path: 'sessions/:id',
    canActivate: [staffGuard],
    loadComponent: () =>
      import('./features/session-management/session-management').then((m) => m.SessionManagement),
  },
  {
    path: 'privacy',
    loadComponent: () => import('./features/privacy/privacy').then((m) => m.Privacy),
  },
  { path: '**', redirectTo: '' },
];
