import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';

/** Whose picture: the caller's own, or the default for everyone (administrators only). */
export type PhotoScope = 'ME' | 'DEFAULT';

export interface MyActivityPhoto {
  readonly activityId: string;
  readonly scope: PhotoScope;
  readonly version: number;
}

/** Activity pictures: one per instructor and activity, plus an administrator's default. */
@Injectable({ providedIn: 'root' })
export class ActivityPhotoApi {
  private readonly http = inject(HttpClient);

  /** What the caller has set, and the defaults. */
  mine(): Observable<MyActivityPhoto[]> {
    return this.http.get<MyActivityPhoto[]>('/api/me/activity-photos');
  }

  upload(activityId: string, scope: PhotoScope, file: File): Observable<void> {
    const body = new FormData();
    body.append('file', file);
    return this.http.put<void>(`/api/activities/${activityId}/photo`, body, { params: { scope } });
  }

  remove(activityId: string, scope: PhotoScope): Observable<void> {
    return this.http.delete<void>(`/api/activities/${activityId}/photo`, { params: { scope } });
  }
}

/** The address of the picture shown for an activity led by this instructor (or the default). */
export function activityPhotoUrl(
  activityId: string,
  version: number,
  instructorId?: string | null,
): string {
  const who = instructorId ? `instructor=${instructorId}&` : '';
  return `/api/activities/${activityId}/photo?${who}v=${version}`;
}
