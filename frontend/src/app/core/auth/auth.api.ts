import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { Observable } from 'rxjs';
import { ProfileDetails, RegisterRequest, TokenResponse, UserProfile } from './auth.model';

/** Thin client of the identity endpoints. */
@Injectable({ providedIn: 'root' })
export class AuthApi {
  private readonly http = inject(HttpClient);

  register(request: RegisterRequest): Observable<{ id: string }> {
    return this.http.post<{ id: string }>('/api/auth/register', request);
  }

  login(email: string, password: string): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/login', { email, password });
  }

  /** Trades the refresh cookie (sent by the browser, unreadable by scripts) for a new access token. */
  refresh(): Observable<TokenResponse> {
    return this.http.post<TokenResponse>('/api/auth/refresh', null);
  }

  /** Ends the session on the server and clears the cookie. */
  logout(): Observable<void> {
    return this.http.post<void>('/api/auth/logout', null);
  }

  me(): Observable<UserProfile> {
    return this.http.get<UserProfile>('/api/me');
  }

  updateProfile(details: ProfileDetails): Observable<UserProfile> {
    return this.http.put<UserProfile>('/api/me', details);
  }

  changeLanguage(language: 'ca' | 'es'): Observable<UserProfile> {
    return this.http.put<UserProfile>('/api/me/language', { language });
  }

  /** Sends a JPEG or PNG; the server crops it square and shrinks it. */
  uploadPhoto(file: File): Observable<UserProfile> {
    const body = new FormData();
    body.append('file', file);
    return this.http.put<UserProfile>('/api/me/photo', body);
  }

  removePhoto(): Observable<void> {
    return this.http.delete<void>('/api/me/photo');
  }

  forgotPassword(email: string): Observable<void> {
    return this.http.post<void>('/api/auth/forgot-password', { email });
  }

  resetPassword(token: string, newPassword: string): Observable<void> {
    return this.http.post<void>('/api/auth/reset-password', { token, newPassword });
  }

  verifyEmail(token: string): Observable<void> {
    return this.http.post<void>('/api/auth/verify-email', { token });
  }

  resendVerification(): Observable<void> {
    return this.http.post<void>('/api/auth/resend-verification', null);
  }

  changePassword(currentPassword: string, newPassword: string): Observable<void> {
    return this.http.put<void>('/api/me/password', { currentPassword, newPassword });
  }
}
