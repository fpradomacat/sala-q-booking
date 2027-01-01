import { Routes } from '@angular/router';
import { adminGuard } from './core/auth/admin.guard';
import { authGuard } from './core/auth/auth.guard';
import { instructorGuard } from './core/auth/instructor.guard';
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
    path: 'forgot-password',
    loadComponent: () => import('./features/auth/forgot-password').then((m) => m.ForgotPassword),
  },
  {
    path: 'reset-password',
    loadComponent: () => import('./features/auth/reset-password').then((m) => m.ResetPassword),
  },
  {
    path: 'verify',
    loadComponent: () => import('./features/verify-email/verify-email').then((m) => m.VerifyEmail),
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
    path: 'activities',
    canActivate: [instructorGuard],
    loadComponent: () =>
      import('./features/my-activities/my-activities').then((m) => m.MyActivities),
  },
  {
    path: 'proposals',
    canActivate: [instructorGuard],
    loadComponent: () => import('./features/proposals/my-proposals').then((m) => m.MyProposals),
  },
  {
    path: 'bookings',
    canActivate: [authGuard],
    loadComponent: () => import('./features/my-bookings/my-bookings').then((m) => m.MyBookings),
  },
  {
    path: 'admin',
    canActivate: [adminGuard],
    loadComponent: () => import('./features/admin/admin-shell').then((m) => m.AdminShell),
    children: [
      { path: '', pathMatch: 'full', redirectTo: 'sessions' },
      {
        path: 'sessions',
        loadComponent: () => import('./features/admin/sessions-page').then((m) => m.SessionsPage),
      },
      {
        path: 'proposals',
        loadComponent: () => import('./features/admin/proposals-page').then((m) => m.ProposalsPage),
      },
      {
        path: 'users',
        loadComponent: () => import('./features/admin/users-page').then((m) => m.UsersPage),
      },
    ],
  },
  {
    path: 'class/:id',
    loadComponent: () =>
      import('./features/session-detail/session-detail').then((m) => m.SessionDetail),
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
