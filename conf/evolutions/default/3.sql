-- Current stock recording for the user's own pesticide definitions
-- (first increment of pesticide inventory management, issue #10).
-- Kept in a new revision because 1.sql and 2.sql have already been
-- applied to existing databases.

-- !Ups

-- apply changes
alter table my_pesticide add column stock_quantity decimal(16,3);
alter table my_pesticide add column stock_unit varchar(50);


-- !Downs

-- drop the columns
alter table if exists my_pesticide drop column if exists stock_quantity;
alter table if exists my_pesticide drop column if exists stock_unit;
