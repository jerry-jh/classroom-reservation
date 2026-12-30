-- 2026-12-30 기준 스키마. Hibernate(ddl-auto=update)가 만들던 테이블과 제약 이름까지 같다.
-- 한 번이라도 배포한 뒤에는 이 파일을 고치지 않는다. 바꿀 것은 V2__설명.sql로 새로 만든다.

CREATE TABLE users (
  user_id bigint NOT NULL AUTO_INCREMENT,
  user_email varchar(255) NOT NULL,
  password varchar(255) DEFAULT NULL,
  user_name varchar(255) NOT NULL,
  user_role varchar(255) NOT NULL,
  PRIMARY KEY (user_id),
  UNIQUE KEY UK_33uo7vet9c79ydfuwg1w848f (user_email)
);

CREATE TABLE admins (
  admin_id bigint NOT NULL AUTO_INCREMENT,
  user_id bigint DEFAULT NULL,
  PRIMARY KEY (admin_id),
  CONSTRAINT FKgc8dtql9mkq268detxiox7fpm FOREIGN KEY (user_id) REFERENCES users (user_id)
);

CREATE TABLE facilities (
  facility_id bigint NOT NULL AUTO_INCREMENT,
  facility_name varchar(255) NOT NULL,
  PRIMARY KEY (facility_id)
);

CREATE TABLE rooms (
  room_id bigint NOT NULL AUTO_INCREMENT,
  room_name varchar(255) NOT NULL,
  room_capacity int NOT NULL,
  admin_id bigint DEFAULT NULL,
  facility_id bigint DEFAULT NULL,
  PRIMARY KEY (room_id),
  CONSTRAINT FKq00605i3wb86psgpc5k99201y FOREIGN KEY (admin_id) REFERENCES admins (admin_id),
  CONSTRAINT FKrx0d6w9p97e9cn08hdcs7a7i6 FOREIGN KEY (facility_id) REFERENCES facilities (facility_id)
);

CREATE TABLE reservations (
  reservation_id bigint NOT NULL AUTO_INCREMENT,
  reservation_status enum('AVAILABLE','IN_USE','RESERVED') DEFAULT NULL,
  start_time datetime(6) NOT NULL,
  end_time datetime(6) NOT NULL,
  reservation_date date NOT NULL,
  room_id bigint DEFAULT NULL,
  user_id bigint DEFAULT NULL,
  PRIMARY KEY (reservation_id),
  CONSTRAINT FKljt6q1tp205b0h26eiegc5mx6 FOREIGN KEY (room_id) REFERENCES rooms (room_id),
  CONSTRAINT FKb5g9io5h54iwl2inkno50ppln FOREIGN KEY (user_id) REFERENCES users (user_id)
);

CREATE TABLE reservation_companions (
  reservation_id bigint NOT NULL,
  user_id bigint DEFAULT NULL,
  CONSTRAINT FKb68xl8lm47o66k1xfkj1x4ix FOREIGN KEY (reservation_id) REFERENCES reservations (reservation_id)
);

CREATE TABLE posts (
  post_id bigint NOT NULL AUTO_INCREMENT,
  post_title varchar(255) NOT NULL,
  post_content varchar(255) NOT NULL,
  post_date datetime(6) NOT NULL,
  user_id bigint DEFAULT NULL,
  PRIMARY KEY (post_id),
  CONSTRAINT FK5lidm6cqbc7u4xhqpxm898qme FOREIGN KEY (user_id) REFERENCES users (user_id)
);
