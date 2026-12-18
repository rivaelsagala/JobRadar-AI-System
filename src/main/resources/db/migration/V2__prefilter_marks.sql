-- V2: remember prefilter rejections so the pipeline moves on instead of
-- re-scanning the same batch forever. Forward-only; V1 is untouched.

ALTER TABLE job_posting
    ADD COLUMN prefilter_rejected boolean NOT NULL DEFAULT false,
    ADD COLUMN prefiltered_at timestamptz;

CREATE INDEX job_posting_unscored_idx
    ON job_posting (first_seen_at DESC)
    WHERE prefilter_rejected = false;
