-- Relational schema that replaces the MongoDB "users" and "indexes" collections.
-- The manual PK/SK indexes (EMAIL#, EMPLOYEE_NUMBER#, SUPERVISOR#) become
-- UNIQUE constraints, a foreign key and an index on supervisor_id.

CREATE TABLE users (
    id              UUID                     PRIMARY KEY,
    employee_number VARCHAR(50)              NOT NULL,
    first_name      VARCHAR(100)             NOT NULL,
    last_name       VARCHAR(100)             NOT NULL,
    email           VARCHAR(255)             NOT NULL,
    is_active       BOOLEAN                  NOT NULL DEFAULT TRUE,
    role            INTEGER                  NOT NULL,
    supervisor_id   UUID,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT uk_users_employee_number UNIQUE (employee_number),
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT fk_users_supervisor FOREIGN KEY (supervisor_id) REFERENCES users (id),
    CONSTRAINT ck_users_role CHECK (role IN (1, 2, 3))
);

CREATE INDEX idx_users_supervisor ON users (supervisor_id);
CREATE INDEX idx_users_role ON users (role);

-- A user can belong to several areas (a list of enums in the original version).
CREATE TABLE user_areas (
    user_id  UUID    NOT NULL,
    area_order INTEGER NOT NULL,
    area     INTEGER NOT NULL,
    CONSTRAINT pk_user_areas PRIMARY KEY (user_id, area_order),
    CONSTRAINT fk_user_areas_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_user_areas_area CHECK (area BETWEEN 1 AND 5)
);

-- One workday per employee and day.
CREATE TABLE work_attendances (
    id              UUID                     PRIMARY KEY,
    user_id         UUID                     NOT NULL,
    attendance_date DATE                     NOT NULL,
    check_in_time   TIMESTAMP WITH TIME ZONE NOT NULL,
    check_out_time  TIMESTAMP WITH TIME ZONE,
    status          INTEGER                  NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    version         BIGINT                   NOT NULL DEFAULT 0,
    CONSTRAINT uk_attendance_user_date UNIQUE (user_id, attendance_date),
    CONSTRAINT fk_attendance_user FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE,
    CONSTRAINT ck_attendance_status CHECK (status BETWEEN 1 AND 4),
    CONSTRAINT ck_attendance_times CHECK (check_out_time IS NULL OR check_out_time >= check_in_time)
);

CREATE INDEX idx_attendance_date ON work_attendances (attendance_date);
