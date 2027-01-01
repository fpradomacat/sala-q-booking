# ADR-0013: Activity pictures per instructor, with a default

- Status: Accepted
- Date: 2027-01-01

## Context

Each instructor teaches an activity in their own way, so the picture that represents a class is
better chosen by who leads it. An administrator also wants a picture for an activity that no
instructor has illustrated yet. Profile photos already exist (ADR-0012).

## Decision

- **Model:** `activity_photo(activity_id, owner_id, …)` (V13), one row per instructor and activity.
  The default picture is the same table with the nil UUID as owner, so there is one code path and
  no nullable key. It lives in the `scheduling` module (it belongs to activities); deleting an
  activity deletes its pictures.
- **Which picture a session shows:** the leading instructor's, else the default, else none. The
  session response carries `activityPhotoVersion` (null when none), resolved in bulk for a
  listing, and the page builds `/api/activities/{id}/photo?instructor=<id>&v=<version>`. The
  image endpoint applies the same fallback, so the address is stable for a session.
- **Who may change what:** an instructor or administrator sets or removes their own picture
  (`scope=ME`); only an administrator touches the default (`scope=DEFAULT`). Decided in
  `ActivityPhotoService`, tested. Reading is public, like the activity itself.
- **Images:** the shared `media` module (new Spring Modulith module, depends on nothing) holds
  `ImageNormalizer` and `UploadLimiter`, now used by profile and activity pictures. Activity
  pictures are 3:2 banners, centre-cropped, at most 900 px wide, re-encoded as JPEG; profile
  photos stay square. Both share the upload limit of 10 per hour per person.
- **Caching:** `immutable` for a year; a new upload changes the version, hence the address.

## Consequences

- A session led by an instructor with no picture of their own changes when the default changes,
  which is the intent.
- Leaving out an instructor's picture when they stop teaching is not needed: it is only read for
  their own sessions.
