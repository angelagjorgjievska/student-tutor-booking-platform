-- Development seed data for TutorFlow.
-- Run only against tutordb_dev after Flyway has created the schema.
-- Login password for every demo user: password123

begin;

insert into users (name, surname, date_of_birth, username, email, password, role, created_at)
values
    ('Admin', 'TutorFlow', date '1990-01-15', 'admin', 'admin@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'ADMIN', now()),
    ('Marko', 'Markovski', date '1992-04-15', 'marko.tutor', 'marko.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('Elena', 'Petrova', date '1990-09-20', 'elena.tutor', 'elena.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('David', 'Trajkovski', date '1988-02-11', 'david.tutor', 'david.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('Sara', 'Ilievska', date '1994-07-08', 'sara.tutor', 'sara.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('Nikola', 'Ristov', date '1991-12-03', 'nikola.tutor', 'nikola.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('Marija', 'Kostova', date '1989-05-27', 'marija.tutor', 'marija.tutor@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'TUTOR', now()),
    ('Ana', 'Stojanova', date '2001-03-12', 'ana.student', 'ana.student@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'STUDENT', now()),
    ('Petar', 'Nikolov', date '2000-11-05', 'petar.student', 'petar.student@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'STUDENT', now()),
    ('Jovana', 'Mitrevska', date '2002-06-18', 'jovana.student', 'jovana.student@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'STUDENT', now()),
    ('Stefan', 'Angelov', date '1999-10-22', 'stefan.student', 'stefan.student@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'STUDENT', now()),
    ('Mila', 'Georgieva', date '2003-01-30', 'mila.student', 'mila.student@tutorflow.test',
     '$2a$10$5/7h5aYJghmycMJpY.A.oefXvPEC1/dig2XtwYgfLgfPygRytSRjW', 'STUDENT', now())
on conflict (email) do update set
    name = excluded.name,
    surname = excluded.surname,
    date_of_birth = excluded.date_of_birth,
    username = excluded.username,
    password = excluded.password,
    role = excluded.role;

insert into subjects (name, status)
values
    ('Mathematics', 'APPROVED'),
    ('Physics', 'APPROVED'),
    ('Programming', 'APPROVED'),
    ('Algorithms', 'APPROVED'),
    ('Databases', 'APPROVED'),
    ('English', 'APPROVED'),
    ('German', 'APPROVED'),
    ('Chemistry', 'APPROVED'),
    ('Biology', 'APPROVED'),
    ('Statistics', 'APPROVED'),
    ('Economics', 'APPROVED'),
    ('Academic Writing', 'APPROVED')
on conflict (name) do update set status = 'APPROVED';

insert into subjects (name, status, proposed_by_id, proposal_reason)
select 'Machine Learning', 'PENDING', u.id,
       'Students frequently ask for an introductory university-level Machine Learning subject.'
from users u
where u.email = 'elena.tutor@tutorflow.test'
on conflict (name) do nothing;

insert into subjects (name, status, proposed_by_id, proposal_reason, reviewed_by_id, reviewed_at, admin_message)
select 'General Science', 'REJECTED', tutor.id,
       'A broad science subject for younger students.',
       admin.id, now() - interval '2 days',
       'Please suggest a more specific subject such as Physics, Chemistry, or Biology.'
from users tutor
cross join users admin
where tutor.email = 'david.tutor@tutorflow.test'
  and admin.email = 'admin@tutorflow.test'
on conflict (name) do nothing;

insert into subjects (name, status, proposed_by_id, proposal_reason, reviewed_by_id, reviewed_at, admin_message)
select 'Data Visualization', 'APPROVED', tutor.id,
       'Students need practical guidance on presenting data clearly.',
       admin.id, now() - interval '3 days', 'Approved for the subject directory.'
from users tutor
cross join users admin
where tutor.email = 'elena.tutor@tutorflow.test'
  and admin.email = 'admin@tutorflow.test'
on conflict (name) do nothing;

insert into tutor_profiles
    (user_id, bio, headline, profile_image_url, average_rating, total_sessions)
select u.id, data.bio, data.headline, data.image_url, 0.0, 0
from (
    values
        ('marko.tutor@tutorflow.test',
         'I make mathematics and physics approachable through visual explanations, structured practice, and exam preparation.',
         'Mathematics and physics tutor',
         'https://i.pravatar.cc/300?img=12'),
        ('elena.tutor@tutorflow.test',
         'Software engineer focused on Java, Spring Boot, algorithms, databases, and practical project mentoring.',
         'Java and programming tutor',
         'https://i.pravatar.cc/300?img=47'),
        ('david.tutor@tutorflow.test',
         'University teaching assistant helping students understand chemistry and biology with clear real-world examples.',
         'Chemistry and biology tutor',
         'https://i.pravatar.cc/300?img=11'),
        ('sara.tutor@tutorflow.test',
         'English and academic writing tutor offering conversation practice, grammar support, and essay feedback.',
         'English and academic writing tutor',
         'https://i.pravatar.cc/300?img=32'),
        ('nikola.tutor@tutorflow.test',
         'Data analyst teaching statistics, databases, and practical data reasoning for university assignments.',
         'Statistics and databases tutor',
         'https://i.pravatar.cc/300?img=15'),
        ('marija.tutor@tutorflow.test',
         'German language and economics tutor with personalized plans for school and university students.',
         'German and economics tutor',
         'https://i.pravatar.cc/300?img=44')
) as data(email, bio, headline, image_url)
join users u on u.email = data.email
on conflict (user_id) do update set
    bio = excluded.bio,
    headline = excluded.headline,
    profile_image_url = excluded.profile_image_url;

insert into tutor_subjects (tutor_profile_id, subject_id, price)
select tp.id, s.id, data.price
from (
    values
        ('marko.tutor@tutorflow.test', 'Mathematics', 18.00::numeric),
        ('marko.tutor@tutorflow.test', 'Physics', 20.00::numeric),
        ('elena.tutor@tutorflow.test', 'Programming', 24.00::numeric),
        ('elena.tutor@tutorflow.test', 'Algorithms', 26.00::numeric),
        ('elena.tutor@tutorflow.test', 'Databases', 23.00::numeric),
        ('david.tutor@tutorflow.test', 'Chemistry', 19.00::numeric),
        ('david.tutor@tutorflow.test', 'Biology', 18.00::numeric),
        ('sara.tutor@tutorflow.test', 'English', 17.00::numeric),
        ('sara.tutor@tutorflow.test', 'Academic Writing', 20.00::numeric),
        ('nikola.tutor@tutorflow.test', 'Statistics', 22.00::numeric),
        ('nikola.tutor@tutorflow.test', 'Databases', 21.00::numeric),
        ('marija.tutor@tutorflow.test', 'German', 17.00::numeric),
        ('marija.tutor@tutorflow.test', 'Economics', 19.00::numeric)
) as data(email, subject_name, price)
join users u on u.email = data.email
join tutor_profiles tp on tp.user_id = u.id
join subjects s on s.name = data.subject_name
on conflict (tutor_profile_id, subject_id) do update set price = excluded.price;

-- Future calendar slots. Re-running the script on the same day does not duplicate them.
insert into availability_slots (tutor_id, start_time, end_time, booked)
select tp.id,
       current_date + data.day_offset + data.start_at,
       current_date + data.day_offset + data.end_at,
       false
from (
    values
        ('marko.tutor@tutorflow.test', 1, time '09:00', time '10:00'),
        ('marko.tutor@tutorflow.test', 1, time '10:30', time '11:30'),
        ('marko.tutor@tutorflow.test', 3, time '17:00', time '18:00'),
        ('elena.tutor@tutorflow.test', 1, time '14:00', time '15:00'),
        ('elena.tutor@tutorflow.test', 2, time '16:30', time '17:30'),
        ('elena.tutor@tutorflow.test', 5, time '11:00', time '12:00'),
        ('david.tutor@tutorflow.test', 2, time '09:30', time '10:30'),
        ('david.tutor@tutorflow.test', 4, time '18:00', time '19:00'),
        ('sara.tutor@tutorflow.test', 1, time '12:00', time '13:00'),
        ('sara.tutor@tutorflow.test', 3, time '15:00', time '16:00'),
        ('nikola.tutor@tutorflow.test', 2, time '13:00', time '14:00'),
        ('nikola.tutor@tutorflow.test', 6, time '10:00', time '11:00'),
        ('marija.tutor@tutorflow.test', 3, time '09:00', time '10:00'),
        ('marija.tutor@tutorflow.test', 5, time '17:30', time '18:30')
) as data(email, day_offset, start_at, end_at)
join users u on u.email = data.email
join tutor_profiles tp on tp.user_id = u.id
where not exists (
    select 1
    from availability_slots slot
    where slot.tutor_id = tp.id
      and slot.start_time = current_date + data.day_offset + data.start_at
);

-- Booking slots use stable demo booking links to avoid creating new historical
-- slots when the seed is run on a later day.
insert into availability_slots (tutor_id, start_time, end_time, booked)
select tp.id,
       current_date + data.day_offset + data.start_at,
       current_date + data.day_offset + data.end_at,
       data.booked
from (
    values
        ('marko.tutor@tutorflow.test', -14, time '10:00', time '11:00', true, 'demo://completed-math'),
        ('elena.tutor@tutorflow.test', -10, time '16:00', time '17:00', true, 'demo://completed-programming'),
        ('sara.tutor@tutorflow.test', -7, time '12:00', time '13:00', true, 'demo://completed-english'),
        ('nikola.tutor@tutorflow.test', -5, time '18:00', time '19:00', false, 'demo://cancelled-statistics'),
        ('elena.tutor@tutorflow.test', -3, time '15:00', time '16:00', true, 'demo://not-held-programming'),
        ('marko.tutor@tutorflow.test', 2, time '13:00', time '14:00', true, 'demo://upcoming-math')
) as data(email, day_offset, start_at, end_at, booked, meet_link)
join users u on u.email = data.email
join tutor_profiles tp on tp.user_id = u.id
where not exists (select 1 from bookings booking where booking.meet_link = data.meet_link)
  and not exists (
    select 1
    from availability_slots slot
    where slot.tutor_id = tp.id
      and slot.start_time = current_date + data.day_offset + data.start_at
);

insert into bookings
    (tutor_id, student_id, slot_id, subject_id, topic, meet_link, status, created_at, not_held_reason)
select tp.id, student.id, slot.id, subject.id,
       data.topic, data.meet_link, data.status, slot.start_time - interval '3 days',
       case when data.status = 'NOT_HELD' then 'STUDENT_DID_NOT_ATTEND' end
from (
    values
        ('marko.tutor@tutorflow.test', 'ana.student@tutorflow.test', 'Mathematics',
         -14, time '10:00', 'Calculus derivatives and exam exercises',
         'demo://completed-math', 'COMPLETED'),
        ('elena.tutor@tutorflow.test', 'petar.student@tutorflow.test', 'Programming',
         -10, time '16:00', 'Spring Boot service and repository layers',
         'demo://completed-programming', 'COMPLETED'),
        ('sara.tutor@tutorflow.test', 'jovana.student@tutorflow.test', 'English',
         -7, time '12:00', 'Academic presentation practice',
         'demo://completed-english', 'COMPLETED'),
        ('nikola.tutor@tutorflow.test', 'stefan.student@tutorflow.test', 'Statistics',
         -5, time '18:00', 'Hypothesis testing',
         'demo://cancelled-statistics', 'CANCELLED'),
        ('elena.tutor@tutorflow.test', 'petar.student@tutorflow.test', 'Programming',
         -3, time '15:00', 'Java collections practice',
         'demo://not-held-programming', 'NOT_HELD'),
        ('marko.tutor@tutorflow.test', 'mila.student@tutorflow.test', 'Mathematics',
         2, time '13:00', 'Exam preparation: integrals',
         'demo://upcoming-math', 'BOOKED')
) as data(tutor_email, student_email, subject_name, day_offset, start_at, topic, meet_link, status)
join users tutor_user on tutor_user.email = data.tutor_email
join tutor_profiles tp on tp.user_id = tutor_user.id
join users student on student.email = data.student_email
join subjects subject on subject.name = data.subject_name
join availability_slots slot
  on slot.tutor_id = tp.id
 and slot.start_time = current_date + data.day_offset + data.start_at
where not exists (
    select 1 from bookings booking where booking.meet_link = data.meet_link
)
  and not exists (select 1 from bookings booking where booking.slot_id = slot.id);

update availability_slots slot
set booked = (booking.status <> 'CANCELLED')
from bookings booking
where booking.slot_id = slot.id
  and booking.meet_link in ('demo://cancelled-statistics', 'demo://upcoming-math');

update bookings
set cancelled_by = 'STUDENT',
    cancellation_reason = 'The student had an unexpected university exam.',
    cancelled_at = created_at + interval '1 day'
where meet_link = 'demo://cancelled-statistics';

insert into reviews (booking_id, tutor_id, student_id, rating, comment, created_at)
select booking.id, booking.tutor_id, booking.student_id, data.rating, data.comment,
       booking.created_at + interval '4 days'
from (
    values
        ('demo://completed-math', 5, 'Marko explained difficult calculus problems clearly and patiently.'),
        ('demo://completed-programming', 5, 'Excellent practical Spring Boot session with useful examples.'),
        ('demo://completed-english', 4, 'Very helpful feedback and a comfortable learning atmosphere.')
) as data(meet_link, rating, comment)
join bookings booking on booking.meet_link = data.meet_link
where not exists (
    select 1 from reviews review where review.booking_id = booking.id
);

insert into payments (booking_id, amount, currency, status, provider_reference, created_at)
select booking.id, data.amount, 'USD', data.status, data.reference, booking.created_at
from (
    values
        ('demo://completed-math', 18.00::double precision, 'PAID', 'demo-paid-math'),
        ('demo://completed-programming', 24.00::double precision, 'PAID', 'demo-paid-programming'),
        ('demo://completed-english', 17.00::double precision, 'PAID', 'demo-paid-english'),
        ('demo://cancelled-statistics', 22.00::double precision, 'REFUNDED', 'demo-refunded-statistics'),
        ('demo://not-held-programming', 24.00::double precision, 'PAID', 'demo-paid-not-held-programming'),
        ('demo://upcoming-math', 18.00::double precision, 'PAID', 'demo-paid-upcoming-math')
) as data(meet_link, amount, status, reference)
join bookings booking on booking.meet_link = data.meet_link
where not exists (
    select 1 from payments payment where payment.booking_id = booking.id
);

insert into lesson_materials
    (booking_id, tutor_id, student_id, type, title, content, file_url, created_at)
select booking.id, booking.tutor_id, booking.student_id,
       data.type, data.title, data.content, data.file_url, now() - interval '1 day'
from (
    values
        ('demo://completed-math', 'TEXT', 'Practice tasks',
         'Solve exercises 4, 6, and 9 from the derivatives worksheet.', null),
        ('demo://completed-programming', 'LINK', 'Spring Boot reference',
         'Review dependency injection and transaction boundaries before the next session.',
         'https://docs.spring.io/spring-framework/reference/core/beans/dependencies/factory-collaborators.html'),
        ('demo://completed-english', 'TEXT', 'Presentation feedback',
         'Focus on a slower introduction and use transitions between the main points.', null)
) as data(meet_link, type, title, content, file_url)
join bookings booking on booking.meet_link = data.meet_link
where not exists (
    select 1
    from lesson_materials material
    where material.booking_id = booking.id
      and material.title = data.title
);

insert into booking_issues
    (booking_id, slot_id, reported_by_user_id, issue_type, status, description, reported_at)
select booking.id, booking.slot_id, booking.student_id, 'TECHNICAL_PROBLEM', 'OPEN',
       'The audio briefly dropped during the lesson.', slot.start_time + interval '2 hours'
from bookings booking
join availability_slots slot on slot.id = booking.slot_id
where booking.meet_link = 'demo://completed-english'
  and booking.status = 'COMPLETED'
on conflict (booking_id, slot_id) do nothing;

insert into booking_history
    (booking_id, booking_issue_id, changed_by_user_id, action, previous_slot_id,
     new_slot_id, previous_status, new_status, reason, created_at)
select booking.id, issue.id, issue.reported_by_user_id, 'ISSUE_REPORTED', booking.slot_id,
       booking.slot_id, booking.status, booking.status, issue.description, issue.reported_at
from bookings booking
join booking_issues issue on issue.booking_id = booking.id and issue.slot_id = booking.slot_id
where booking.meet_link = 'demo://completed-english'
  and issue.issue_type = 'TECHNICAL_PROBLEM'
  and issue.reported_by_user_id = booking.student_id
  and not exists (
      select 1 from booking_history history
      where history.booking_issue_id = issue.id and history.action = 'ISSUE_REPORTED'
  );

insert into booking_history
    (booking_id, changed_by_user_id, action, new_slot_id, new_status, created_at)
select booking.id, booking.student_id, 'CREATED', booking.slot_id, 'BOOKED', booking.created_at
from bookings booking
where booking.meet_link in ('demo://upcoming-math', 'demo://not-held-programming')
  and not exists (
      select 1 from booking_history history
      where history.booking_id = booking.id and history.action = 'CREATED'
  );

insert into booking_history
    (booking_id, changed_by_user_id, action, previous_slot_id, new_slot_id,
     previous_status, new_status, reason, created_at)
select booking.id, tutor.user_id, 'NOT_HELD', booking.slot_id, booking.slot_id,
       'BOOKED', 'NOT_HELD', booking.not_held_reason, slot.end_time
from bookings booking
join tutor_profiles tutor on tutor.id = booking.tutor_id
join availability_slots slot on slot.id = booking.slot_id
where booking.meet_link = 'demo://not-held-programming'
  and booking.status = 'NOT_HELD'
  and not exists (
      select 1 from booking_history history
      where history.booking_id = booking.id and history.action = 'NOT_HELD'
  );

-- Match the displayed statistics to the completed lessons and their reviews.
update tutor_profiles tutor
set average_rating = coalesce((
        select avg(review.rating)::double precision
        from reviews review
        join bookings booking on booking.id = review.booking_id
        where review.tutor_id = tutor.id and booking.status = 'COMPLETED'
    ), 0.0),
    total_sessions = (
        select count(*) from bookings booking
        where booking.tutor_id = tutor.id and booking.status = 'COMPLETED'
    )
from users u
where u.id = tutor.user_id
  and u.email in (
      'marko.tutor@tutorflow.test', 'elena.tutor@tutorflow.test',
      'david.tutor@tutorflow.test', 'sara.tutor@tutorflow.test',
      'nikola.tutor@tutorflow.test', 'marija.tutor@tutorflow.test'
  );

commit;
