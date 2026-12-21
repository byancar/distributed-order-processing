-- Local development credentials. Each service connects using its own database owner.
CREATE USER orders WITH PASSWORD 'local-orders';
CREATE USER inventory WITH PASSWORD 'local-inventory';
CREATE USER shipping WITH PASSWORD 'local-shipping';
CREATE USER carrier WITH PASSWORD 'local-carrier';
CREATE DATABASE orders OWNER orders;
CREATE DATABASE inventory OWNER inventory;
CREATE DATABASE shipping OWNER shipping;
CREATE DATABASE carrier OWNER carrier;
REVOKE CONNECT ON DATABASE orders FROM PUBLIC;
REVOKE CONNECT ON DATABASE inventory FROM PUBLIC;
REVOKE CONNECT ON DATABASE shipping FROM PUBLIC;
REVOKE CONNECT ON DATABASE carrier FROM PUBLIC;
