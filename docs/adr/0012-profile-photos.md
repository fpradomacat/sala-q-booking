# ADR-0012: Profile photos stored in PostgreSQL

- Status: Accepted
- Date: 2027-01-01

## Context

People may want a photo on their profile, and instructors' photos should appear on the class
page. The app runs on free-tier hosting with one PostgreSQL database and no object storage, and
the project avoids new dependencies and services where it can.

## Decision

- **Storage:** a `user_photo` table (V12), one row per person, apart from `app_user` so that user
  queries never load the bytes. Photos are part of the database backup. If the centre outgrows
  this, the `UserPhotos` port can be implemented over object storage without touching the rest.
- **Processing:** every upload is decoded and re-encoded on the server with `javax.imageio` (no new
  dependency): only JPEG and PNG, recognised by their first bytes; at most 5 MB; the size in pixels
  is read from the header and refused above 6000 px a side or 24 M pixels before decoding (a small
  file cannot expand into memory); cropped square around the centre; at most 480 px; JPEG quality
  0.85, transparency on white. This also drops EXIF (locations) and anything embedded.
- **Limits:** 10 uploads per person per hour (in memory, like the login limiter); multipart limit
  5 MB (6 MB request), nginx `client_max_body_size 6m` for `/api/`.
- **Visibility:** an instructor's or administrator's photo is public (`GET /api/users/{id}/photo`
  is open, and the class page shows it). A client's photo is seen only by that person and by staff;
  anyone else gets 404, the same answer as for "no photo". The route is explicitly permitted in
  `SecurityConfig`, with the rule inside `ProfilePhotoService`, and tested.
- **Caching:** the profile and class responses carry `photoVersion` (the time of the last upload);
  images are requested as `/photo?v=<version>` and served `immutable` for a year, `public` for
  staff photos and `private` for clients'. A restricted photo is fetched with the session token
  and shown from memory, because an image tag cannot send headers.
- **Privacy:** the privacy policy mentions the photo; it can be removed at any time and is deleted
  with the account (`ON DELETE CASCADE`).

## Consequences

- Activity photos per instructor (next) reuse `ImageNormalizer` with another target size.
- Database size grows by about 30–60 KB per photo.
