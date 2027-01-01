import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** The picture of an activity (only its owner can change it). */
@Injectable({ providedIn: 'root' })
export class ActivityPhotoApi {
  private readonly http = inject(HttpClient);

  upload(activityId: string, file: File): Observable<void> {
    const body = new FormData();
    body.append('file', file);
    return this.http.put<void>(`/api/activities/${activityId}/photo`, body);
  }

  remove(activityId: string): Observable<void> {
    return this.http.delete<void>(`/api/activities/${activityId}/photo`);
  }
}

/** The address of an activity's picture; the version changes with every upload. */
export function activityPhotoUrl(activityId: string, version: number): string {
  return `/api/activities/${activityId}/photo?v=${version}`;
}
