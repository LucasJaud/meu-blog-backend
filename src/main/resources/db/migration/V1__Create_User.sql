CREATE TABLE IF NOT EXISTS tb_users(
    id integer primary key,
    username varchar(45) NOT NULL,
    password varchar(255) NULL,
    role varchar(10) NOT NULL
);