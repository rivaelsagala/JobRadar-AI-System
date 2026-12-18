-- V3: drop the legacy global sources (remotive, arbeitnow) and everything
-- derived from them. The project now ingests only Glints Indonesia.

delete from application_event
where application_id in (
    select a.id from application a
    join job_posting p on p.id = a.job_id
    where p.source in ('remotive', 'arbeitnow')
);

delete from application
where job_id in (select id from job_posting where source in ('remotive', 'arbeitnow'));

delete from notification
where job_id in (select id from job_posting where source in ('remotive', 'arbeitnow'));

delete from job_score
where job_id in (select id from job_posting where source in ('remotive', 'arbeitnow'));

delete from job_embedding
where job_id in (select id from job_posting where source in ('remotive', 'arbeitnow'));

delete from job_posting
where source in ('remotive', 'arbeitnow');

delete from source_run
where source in ('remotive', 'arbeitnow');
