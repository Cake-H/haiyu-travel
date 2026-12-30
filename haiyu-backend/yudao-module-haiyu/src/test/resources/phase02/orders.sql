CREATE TABLE svc_ticket(tenant_id int,store_id int,is_deleted int,status int);
INSERT INTO svc_ticket VALUES(10,1,0,1),(10,1,0,2),(10,1,0,3),(10,1,0,4),(11,1,0,1),(10,2,0,1),(10,1,1,1);
CREATE TABLE rent_rental_order(tenant_id int,store_id int,is_deleted int,status int, gmt_create timestamp,rent_start_at timestamp,rent_end_at timestamp);
INSERT INTO rent_rental_order VALUES
(10,1,0,3,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(10,1,0,4,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(10,1,0,5,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(11,1,0,3,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(10,2,0,4,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(10,1,1,4,CURRENT_DATE,CURRENT_DATE,CURRENT_DATE),
(10,1,0,3,DATEADD(DAY,-1,CURRENT_DATE),DATEADD(DAY,1,CURRENT_DATE),CURRENT_DATE);
