export type Role = 'CLIENT' | 'INSTRUCTOR' | 'ADMIN';

/** The signed-in person as GET /api/me returns them. */
export interface UserProfile {
  readonly id: string;
  readonly email: string;
  readonly firstName: string;
  readonly lastName: string;
  /** First and last name together, for showing the person. */
  readonly displayName: string;
  readonly phone: string | null;
  readonly role: Role;
  /** False until the person follows the link in the e-mail; they cannot book before. */
  readonly emailVerified: boolean;
  /** Changes whenever the profile photo is replaced; absent when there is none. */
  readonly photoVersion?: number | null;
  /** The language the person uses; their e-mails are written in it too. */
  readonly language?: 'ca' | 'es';
}

export interface TokenResponse {
  readonly accessToken: string;
  readonly tokenType: 'Bearer';
  readonly expiresInSeconds: number;
}

/** What a signed-in person may correct about themselves. */
export interface ProfileDetails {
  readonly firstName: string;
  readonly lastName: string;
  readonly phone: string;
}

export interface RegisterRequest {
  readonly email: string;
  readonly firstName: string;
  readonly lastName: string;
  readonly phone: string;
  readonly password: string;
  readonly acceptsPrivacyPolicy: boolean;
  /** The language in use while signing up; the server keeps it for e-mails. */
  readonly language?: 'ca' | 'es';
}

/** Same rules as the backend (PasswordPolicy), so most mistakes are caught before sending. */
export const PASSWORD_MIN_LENGTH = 10;
export const PASSWORD_MAX_LENGTH = 128;

/** Same shape the backend accepts for e-mail addresses. */
export const EMAIL_PATTERN = /^[^@\s]+@[^@\s]+\.[^@\s]+$/;
