import { SessionScope } from './admin.model';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Role, UserProfile } from '../auth/auth.model';
import { Activity, NewActivity, NewSession, NewUser, Room } from './admin.model';

/** Thin client of the administration endpoints (all of them need the ADMIN role). */
@Injectable({ providedIn: 'root' })
export class AdminApi {
  private readonly http = inject(HttpClient);

  activities(): Observable<Activity[]> {
    return this.http.get<Activity[]>('/api/admin/activities');
  }

  createActivity(activity: NewActivity): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/admin/activities', activity);
  }

  rooms(): Observable<Room[]> {
    return this.http.get<Room[]>('/api/admin/rooms');
  }

  updateActivity(id: string, activity: NewActivity): Observable<void> {
    return this.http.put<void>(`/api/admin/activities/${id}`, activity);
  }

  deleteActivity(id: string): Observable<void> {
    return this.http.delete<void>(`/api/admin/activities/${id}`);
  }

  /** People matching `text` in name or e-mail (the server caps `limit` at 50). */
  users(role?: Role, text = '', limit?: number): Observable<UserProfile[]> {
    let params = new HttpParams();
    if (role) {
      params = params.set('role', role);
    }
    if (text.trim()) {
      params = params.set('q', text.trim());
    }
    if (limit) {
      params = params.set('limit', limit);
    }
    return this.http.get<UserProfile[]>('/api/admin/users', { params });
  }

  createUser(user: NewUser): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/admin/users', user);
  }

  changeRole(userId: string, role: Role): Observable<void> {
    return this.http.put<void>(`/api/admin/users/${userId}/role`, { role });
  }

  scheduleSession(session: NewSession): Observable<{ id: string; ids: string[] }> {
    return this.http.post<{ id: string; ids: string[] }>('/api/admin/sessions', session);
  }

  cancelSession(sessionId: string, scope: SessionScope = 'THIS'): Observable<void> {
    return this.http.post<void>(`/api/admin/sessions/${sessionId}/cancel`, null, {
      params: scope === 'THIS' ? {} : { scope },
    });
  }
}
