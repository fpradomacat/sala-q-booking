import { Routes } from '@angular/router';

export const routes: Routes = [
  {
    path: '',
    pathMatch: 'full',
    loadComponent: () => import('./features/calendar/week-calendar').then((m) => m.WeekCalendar),
  },
  { path: '**', redirectTo: '' },
];
