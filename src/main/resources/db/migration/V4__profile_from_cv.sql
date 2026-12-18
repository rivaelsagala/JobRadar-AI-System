-- V4: the profile lives in the database, seeded from docs/CV Rivael Sugianto Sagala.pdf.
-- Environment PROFILE_* values are only a fallback for an empty table and no longer
-- overwrite what the owner has stored here.

delete from profile;

insert into profile (version, headline, summary, skills, preferred_locations, remote_ok, min_salary, updated_at)
values (
    2,
    'Software Engineer (Backend/Full Stack)',
    $$Software Engineer and Applied Software Engineering Technology graduate from Del Institute of Technology (GPA: 3.69/4.00), with hands-on experience in full-stack and backend application development through industry internship and software projects. Experienced in building web applications, developing REST APIs, integrating enterprise systems, and working with PostgreSQL and MySQL. Proficient in React.js, Next.js, Java Spring Boot, Python, and Go, with familiarity in Linux environments, VPS, Docker, and application deployment. Experience: Full Stack Developer Intern at PT Moonlay Technologies (React, TypeScript, Next.js, Flask REST APIs, PostgreSQL, RAG); Indonesia Research Training Program at Garuda Ace; freelance Laravel developer.$$,
    $$["java","javascript","typescript","python","go","php","sql","c++","spring boot","react","next.js","laravel","fastapi","flask","go fiber","postgresql","mysql","mongodb","supabase","firebase","git","github","linux","docker","docker compose","render","vercel","vps","ai agents","multi-agent systems","rag","lora fine-tuning","prompt engineering"]$$::jsonb,
    $$["Jakarta"]$$::jsonb,
    true,
    null,
    now()
);
