CREATE USER IF NOT EXISTS 'judemoses'@'%' IDENTIFIED BY 'Ac123@database';
ALTER USER 'judemoses'@'%' IDENTIFIED WITH mysql_native_password BY 'Ac123@database';
GRANT ALL PRIVILEGES ON *.* TO 'judemoses'@'%' WITH GRANT OPTION;
FLUSH PRIVILEGES;
SELECT user, host FROM mysql.user;
SHOW DATABASES;
