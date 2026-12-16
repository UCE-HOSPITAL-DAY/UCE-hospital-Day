-- DP-98: roster of students that the university approved as active (BR-33).
-- Emails are stored trimmed and in lower case, the same form as VerifiedEmail, so a plain
-- equality finds the entry. Real rosters come from an institutional source (N03); the demo loads
-- a synthetic one from db/demo.
CREATE TABLE identity.student_roster (
    email  VARCHAR(254) NOT NULL,
    active BOOLEAN      NOT NULL,
    CONSTRAINT pk_student_roster PRIMARY KEY (email),
    CONSTRAINT ck_student_roster_email_lowercase CHECK (email = lower(email))
);
