-- Demo users (the same ones listed in the README of the MongoDB version).
-- Areas: 1=Operations, 2=Logistics, 3=Human Resources, 4=Finance, 5=IT
-- Roles: 1=USER, 2=SUPERVISOR, 3=ADMIN

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('db2f9f14-2701-4111-998b-68b20cc237a6', 'EMP345', 'Juan Esteban', 'Vasco Giraldo', 'juan@gmail.com', TRUE, 3, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('7441c8e7-394b-4b0e-90c5-3210fdd8f957', 'S001', 'Supervisor', 'Uno', 's1@gmail.com', TRUE, 2, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('8f97ca9b-5309-4dae-9b6f-0f0732bbfc86', 'S002', 'Supervisor', 'Dos', 's2@gmail.com', TRUE, 2, NULL, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b', 'U001', 'User', 'Uno', 'u1@gmail.com', TRUE, 1, '7441c8e7-394b-4b0e-90c5-3210fdd8f957', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('06754e32-e7fb-4115-a015-1c51c3b0a170', 'U002', 'User', 'Dos', 'u2@gmail.com', TRUE, 1, '7441c8e7-394b-4b0e-90c5-3210fdd8f957', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO users (id, employee_number, first_name, last_name, email, is_active, role, supervisor_id, created_at, updated_at)
VALUES ('25923afd-d793-436a-b9be-61ff7e14574c', 'U003', 'User', 'Tres', 'u3@gmail.com', TRUE, 1, '8f97ca9b-5309-4dae-9b6f-0f0732bbfc86', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP);

INSERT INTO user_areas (user_id, area_order, area) VALUES
    ('db2f9f14-2701-4111-998b-68b20cc237a6', 0, 3),
    ('7441c8e7-394b-4b0e-90c5-3210fdd8f957', 0, 1),
    ('7441c8e7-394b-4b0e-90c5-3210fdd8f957', 1, 2),
    ('7441c8e7-394b-4b0e-90c5-3210fdd8f957', 2, 3),
    ('7441c8e7-394b-4b0e-90c5-3210fdd8f957', 3, 4),
    ('8f97ca9b-5309-4dae-9b6f-0f0732bbfc86', 0, 1),
    ('8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b', 0, 2),
    ('8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b', 1, 4),
    ('8018b4c7-0d1c-4ea2-8fdd-e6a3111be65b', 2, 5),
    ('06754e32-e7fb-4115-a015-1c51c3b0a170', 0, 1),
    ('06754e32-e7fb-4115-a015-1c51c3b0a170', 1, 3),
    ('25923afd-d793-436a-b9be-61ff7e14574c', 0, 1),
    ('25923afd-d793-436a-b9be-61ff7e14574c', 1, 2);
