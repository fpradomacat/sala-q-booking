-- The language a person uses the app in; it also decides the language of the e-mails we send them.
ALTER TABLE app_user ADD COLUMN language VARCHAR(2) NOT NULL DEFAULT 'ca';
