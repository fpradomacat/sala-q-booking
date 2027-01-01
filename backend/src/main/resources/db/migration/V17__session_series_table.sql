-- What a series is, so an open-ended one can be kept on the calendar as time passes.
CREATE TABLE session_series
(
    id               UUID                     NOT NULL PRIMARY KEY,
    kind             VARCHAR(10)              NOT NULL,
    open_ended       BOOLEAN                  NOT NULL,
    first_starts_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX session_series_open_idx ON session_series (id) WHERE open_ended;
