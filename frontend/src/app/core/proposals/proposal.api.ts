import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { Activity, NewSession, Room } from '../admin/admin.model';
import { Proposal } from './proposal.model';

/** What an instructor proposes, and what an administrator decides. */
export type NewProposal = Omit<NewSession, 'instructorId'>;

@Injectable({ providedIn: 'root' })
export class ProposalApi {
  private readonly http = inject(HttpClient);

  // Instructors
  activities(): Observable<Activity[]> {
    return this.http.get<Activity[]>('/api/instructor/proposals/activities');
  }

  rooms(): Observable<Room[]> {
    return this.http.get<Room[]>('/api/instructor/proposals/rooms');
  }

  propose(proposal: NewProposal): Observable<{ id: string; ids: string[] }> {
    return this.http.post<{ id: string; ids: string[] }>('/api/instructor/proposals', proposal);
  }

  mine(): Observable<Proposal[]> {
    return this.http.get<Proposal[]>('/api/instructor/proposals');
  }

  withdraw(id: string): Observable<void> {
    return this.http.post<void>(`/api/instructor/proposals/${id}/withdraw`, null);
  }

  // Administrators
  pending(): Observable<Proposal[]> {
    return this.http.get<Proposal[]>('/api/admin/proposals');
  }

  confirm(id: string): Observable<void> {
    return this.http.post<void>(`/api/admin/proposals/${id}/confirm`, null);
  }

  reject(id: string, reason: string): Observable<void> {
    return this.http.post<void>(`/api/admin/proposals/${id}/reject`, { reason });
  }
}
