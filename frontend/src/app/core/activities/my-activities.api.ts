import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Activity, NewActivity } from '../admin/admin.model';

/** An instructor's own activities (every route needs the INSTRUCTOR role). */
@Injectable({ providedIn: 'root' })
export class MyActivitiesApi {
  private readonly http = inject(HttpClient);

  list(): Observable<Activity[]> {
    return this.http.get<Activity[]>('/api/instructor/activities');
  }

  create(activity: NewActivity): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/instructor/activities', activity);
  }

  update(id: string, activity: NewActivity): Observable<void> {
    return this.http.put<void>(`/api/instructor/activities/${id}`, activity);
  }

  delete(id: string): Observable<void> {
    return this.http.delete<void>(`/api/instructor/activities/${id}`);
  }
}
