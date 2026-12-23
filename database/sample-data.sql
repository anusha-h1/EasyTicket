-- Use the dev profile to generate users, event dates, posters and inventory in Fixtures.java.
-- Optional development offers. Can also be run after setup to restore missing demo codes.
USE easyticket_db;
INSERT IGNORE INTO coupons(code,kind,amount,minimum,cap,expires,quota,first_only)
VALUES ('EASY10','PERCENT',10,100,150,UTC_TIMESTAMP()+INTERVAL 90 DAY,500,0),
       ('WELCOME','FIXED',75,200,75,UTC_TIMESTAMP()+INTERVAL 30 DAY,100,1);
SELECT city,COUNT(*) AS events FROM events GROUP BY city;
SELECT tier,COUNT(*) AS inventory FROM show_seats i JOIN seats s ON i.seat=s.id GROUP BY tier;
