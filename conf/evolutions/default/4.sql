-- Last full backup export time of the user, used for the periodic
-- backup reminder (issue #116). Kept in a new revision because 1.sql,
-- 2.sql and 3.sql have already been applied to existing databases.

-- !Ups

-- apply changes
alter table app_user add column last_backup_at timestamp;


-- !Downs

-- drop the column
alter table if exists app_user drop column if exists last_backup_at;

