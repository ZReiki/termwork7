-- drop database лише для розробки, на робочому сервері його треба буде прибрати
drop database if exists thesis_flow;

-- створення бази даних із підтримкою кирилиці та спецсимволів (utf8mb4)
create database if not exists thesis_flow
  character set utf8mb4
  collate utf8mb4_unicode_ci;

-- обираємо створену БД
use thesis_flow;

-- 1. таблиця користувачів (спільна точка входу в систему для всіх ролей)
create table users (
  user_id bigint auto_increment primary key,                -- унікальний номер користувача
  email varchar(150) not null unique,                       -- логін (пошта), має бути унікальним
  password_hash varchar(255) not null,                      -- хешований пароль (bcrypt)
  last_name varchar(100) not null,                          -- прізвище
  first_name varchar(100) not null,                         -- ім'я
  middle_name varchar(100) null,                            -- по батькові (необов'язкове поле)
  is_active boolean not null default true,                  -- чи активний акаунт (false = деактивовано)
  created_at datetime not null default current_timestamp    -- дата і час створення акаунта
);

-- 2. довідник системних ролей (admin, curator, teacher, student)
-- статуси й типи в інших таблицях пишуться великими літерами, як константи enum у java
create table roles (
  role_id int auto_increment primary key,   -- унікальний номер ролі
  code varchar(32) not null unique,         -- системний код ролі для spring security
  name varchar(64) not null                 -- назва ролі українською мовою
);

-- 3. проміжна таблиця зв'язку користувачів і ролей (багато до багатьох)
-- дозволяє одному викладачу одночасно мати ролі викладача і куратора
create table user_roles (
  user_id bigint not null,          -- посилання на користувача
  role_id int not null,             -- посилання на роль
  primary key (user_id, role_id),   -- складений первинний ключ
  constraint fk_user_roles_user foreign key (user_id) references users(user_id) on delete cascade,
  constraint fk_user_roles_role foreign key (role_id) references roles(role_id) on delete cascade
);

-- 4. таблиця викладачів (наукових керівників)
create table teachers (
  teacher_id bigint auto_increment primary key,     -- унікальний номер викладача
  user_id bigint not null unique,                   -- зв'язок один-до-одного з таблицею користувачів
  academic_title varchar(100) null,                 -- вчене звання або посада (наприклад, доцент)
  degree varchar(100) null,                         -- науковий ступінь (наприклад, к.т.н.)
  constraint fk_teachers_user foreign key (user_id) references users(user_id) on delete cascade
);

-- 5. таблиця академічних груп
-- назва academic_groups замість groups, бо слово groups є зарезервованим у mysql 8
create table academic_groups (
  group_id bigint auto_increment primary key,       -- унікальний номер групи
  name varchar(32) not null unique,                 -- шифр групи (наприклад, 4141)
  admission_year int not null,                      -- рік вступу
  specialty_code varchar(100) null,                 -- код або назва спеціальності
  department_name varchar(150) null,                -- назва випускової кафедри
  curator_teacher_id bigint not null,               -- викладач, який є куратором цієї групи
  -- restrict забороняє видаляти викладача, поки за ним закріплена хоча б одна група
  constraint fk_groups_curator foreign key (curator_teacher_id) references teachers(teacher_id) on delete restrict
);

-- 6. таблиця студентів
create table students (
  student_id bigint auto_increment primary key,         -- унікальний номер профілю студента
  user_id bigint not null unique,                       -- зв'язок один-до-одного з обліковим записом
  group_id bigint not null,                             -- група, у якій навчається студент
  student_card_no varchar(32) null unique,              -- номер студентського квитка (унікальний, якщо вказано)
  is_headman boolean not null default false,            -- прапорець старости групи (true = староста)
  constraint fk_students_user foreign key (user_id) references users(user_id) on delete cascade,
  constraint fk_students_group foreign key (group_id) references academic_groups(group_id) on delete restrict,
  index idx_students_group_id (group_id)                -- індекс для швидкого пошуку всіх студентів певної групи
);

-- 7. таблиця періодів розподілу (окремо для курсових чи кваліфікаційних робіт групи)
create table distribution_periods (
  period_id bigint auto_increment primary key,          -- унікальний номер періоду
  group_id bigint not null,                             -- для якої групи відкрито розподіл
  title varchar(200) not null,                          -- назва періоду (наприклад, курсова робота з web-технологій)
  work_type varchar(32) not null,                       -- тип роботи (COURSEWORK або QUALIFICATION)
  academic_year varchar(32) not null,                   -- навчальний рік / семестр
  start_date datetime not null,                         -- дата і час початку прийому заявок
  end_date datetime not null,                           -- дата і час завершення прийому заявок
  status varchar(32) not null,                          -- стан періоду (OPEN, CLOSED)
  constraint fk_periods_group foreign key (group_id) references academic_groups(group_id) on delete restrict,
  constraint chk_periods_dates check (end_date > start_date), -- дата завершення має бути пізніше початку
  constraint chk_periods_work_type check (work_type in ('COURSEWORK', 'QUALIFICATION')), -- лише два допустимі типи робіт
  constraint chk_periods_status check (status in ('OPEN', 'CLOSED')) -- лише допустимі стани періоду
);

-- 8. таблиця лімітів (квот) місць викладачів у межах конкретного періоду
create table teacher_quotas (
  quota_id bigint auto_increment primary key,               -- унікальний номер квоти
  period_id bigint not null,                                -- період розподілу
  teacher_id bigint not null,                               -- викладач
  max_students int not null,                                -- максимальна кількість студентів у викладача в цьому періоді
  -- один викладач може мати лише один запис квоти в межах одного періоду
  unique key uq_quota_period_teacher (period_id, teacher_id),
  constraint fk_quotas_period foreign key (period_id) references distribution_periods(period_id) on delete cascade,
  constraint fk_quotas_teacher foreign key (teacher_id) references teachers(teacher_id) on delete cascade,
  constraint chk_quotas_max check (max_students >= 1)       -- ліміт має бути цілим числом не менше 1
);

-- 9. таблиця тем робіт
create table topics (
  topic_id bigint auto_increment primary key,       -- унікальний номер теми
  period_id bigint not null,                        -- період, до якого належить тема
  teacher_id bigint not null,                       -- науковий керівник теми
  proposed_by_student_id bigint null,               -- заповнюється, якщо тему запропонував сам студент
  title varchar(500) not null,                      -- назва теми
  description text null,                            -- детальний опис або завдання до теми
  status varchar(32) not null,                      -- стан теми (ACTIVE або ARCHIVED)
  constraint fk_topics_period foreign key (period_id) references distribution_periods(period_id) on delete cascade,
  constraint fk_topics_teacher foreign key (teacher_id) references teachers(teacher_id) on delete restrict,
  constraint fk_topics_student foreign key (proposed_by_student_id) references students(student_id) on delete set null,
  constraint chk_topics_status check (status in ('ACTIVE', 'ARCHIVED')), -- лише допустимі стани теми
  index idx_topics_period_teacher (period_id, teacher_id) -- індекс для швидкого виведення тем викладача в періоді
);

-- 10. таблиця заявок студентів на вибір керівника та теми
create table selections (
  selection_id bigint auto_increment primary key,           -- унікальний номер заявки
  period_id bigint not null,                                -- період розподілу
  student_id bigint not null,                               -- студент, який подав заявку
  teacher_id bigint not null,                               -- обраний науковий керівник
  topic_id bigint null,                                     -- обрана тема зі списку (null, якщо власна тема або обрано лише керівника)
  proposed_title varchar(500) null,                         -- назва власної теми студента до її схвалення викладачем
  status varchar(32) not null,                              -- статус розгляду (PENDING, ACCEPTED, REJECTED)
  rejection_reason varchar(500) null,                       -- причина відмови, якщо викладач відхилив заявку
  created_at datetime not null default current_timestamp,   -- коли заявку подано
  updated_at datetime null,                                 -- коли студент востаннє редагував заявку
  decided_at datetime null,                                 -- коли викладач прийняв або відхилив заявку
  constraint fk_selections_period foreign key (period_id) references distribution_periods(period_id) on delete cascade,
  constraint fk_selections_student foreign key (student_id) references students(student_id) on delete cascade,
  constraint fk_selections_teacher foreign key (teacher_id) references teachers(teacher_id) on delete restrict,
  constraint fk_selections_topic foreign key (topic_id) references topics(topic_id) on delete set null,
  constraint chk_selections_status check (status in ('PENDING', 'ACCEPTED', 'REJECTED')), -- лише допустимі статуси заявки
  -- індекси для швидкого пошуку вхідних заявок викладача та активної заявки студента
  index idx_selections_period_teacher_status (period_id, teacher_id, status),
  index idx_selections_period_student (period_id, student_id)
);

-- 11. таблиця закріплених робіт (створюється після схвалення заявки або вручну куратором/викладачем)
create table works (
  work_id bigint auto_increment primary key,                -- унікальний номер закріпленої роботи
  period_id bigint not null,                                -- період розподілу
  student_id bigint not null,                               -- студент, за яким закріплено роботу
  teacher_id bigint not null,                               -- затверджений науковий керівник
  -- unique на topic_id не дає закріпити одну тему за двома студентами, але дозволяє кілька значень null (коли тема ще узгоджується)
  topic_id bigint null unique,
  -- посилання на прийняту заявку (null, якщо закріплено вручну після завершення періоду)
  selection_id bigint null unique,
  status varchar(32) not null,                              -- стан роботи (ASSIGNED, у дипломі сюди додаватимуться етапи)
  assigned_at datetime not null default current_timestamp,  -- дата і час закріплення
  -- гарантує, що один студент може мати не більше однієї роботи в межах одного періоду
  unique key uq_works_period_student (period_id, student_id),
  constraint fk_works_period foreign key (period_id) references distribution_periods(period_id) on delete restrict,
  constraint fk_works_student foreign key (student_id) references students(student_id) on delete restrict,
  constraint fk_works_teacher foreign key (teacher_id) references teachers(teacher_id) on delete restrict,
  constraint fk_works_topic foreign key (topic_id) references topics(topic_id) on delete restrict,
  -- якщо заявку видалять, закріплена робота не зникне, а поле selection_id просто стане null
  constraint fk_works_selection foreign key (selection_id) references selections(selection_id) on delete set null,
  -- поки що один стан; нові етапи для диплома треба буде додати й сюди
  constraint chk_works_status check (status in ('ASSIGNED'))
);

-- початкове заповнення довідника ролей
insert into roles (code, name) values
  ('admin', 'адміністратор'),
  ('curator', 'куратор групи'),
  ('teacher', 'викладач'),
  ('student', 'студент');
