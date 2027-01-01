# ADR-0013: Activities belong to instructors; each has its own picture

- Status: Accepted
- Date: 2027-01-01

## Context

The first design had a catalogue of activities kept by administrators ("Yoga", "Breathwork") that
sessions pointed at. In practice the instructors are the ones who decide what they teach and
when; two people who both "do yoga" teach different things under different names. A shared
catalogue is a chore for the administrators and blurs who a class really is.

## Decision

- **An activity belongs to one instructor** (`activity.owner_id`, V14). There is no catalogue and
  administrators have no create/edit/delete for activities. An instructor keeps their own list
  (`/api/instructor/activities`, page "Les meves activitats"): name, description, usual duration,
  default capacity and a picture. Two instructors teaching yoga have two activities.
- **Proposals use own activities only:** an instructor proposes sessions of their activities
  (`ScheduleSessionService` refuses otherwise). An administrator scheduling on someone's behalf
  picks that instructor first, then one of their activities; the server does not restrict it, the
  form does.
- **An activity can be deleted only while it has no sessions**; history is never rewritten. Sessions
  keep the duration and capacity they were created with.
- **The picture is a property of the activity** (`activity_photo`, one row per activity, public),
  set and removed only by its owner. An earlier idea of a default picture chosen by an
  administrator is dropped: with no shared catalogue there is nothing to be a default of.
- **Migration V14:** each existing activity goes to the instructor of its earliest session; one
  nobody ever scheduled is deleted. If several instructors shared one, the later sessions keep
  pointing at it. Pictures of other owners and the default picture are removed.
- **Images:** the shared `media` module (a Spring Modulith module that depends on nothing) holds
  `ImageNormalizer` and `UploadLimiter`, used by profile and activity pictures. Activity pictures
  are 3:2 banners, centre-cropped, at most 900 px wide, re-encoded as JPEG; profile photos stay
  square. Both share the limit of 10 uploads per hour per person. Caching is `immutable` for a
  year; a new upload changes the version and so the address. Sessions carry `activityPhotoVersion`.

## Consequences

- Instructors must create an activity before their first proposal; the proposals page says so.
- An administrator cannot fix an instructor's activity; they ask the instructor.
- "Reports per activity" will be per instructor's activity, not per kind of class.
