-- V2: seed 5 initial users

INSERT INTO users (id, email, phone_number, created_at) VALUES
    (1, 'alice@example.com', '+1-555-0101', CURRENT_TIMESTAMP),
    (2, 'bob@example.com',   '+1-555-0102', CURRENT_TIMESTAMP),
    (3, 'carol@example.com', '+1-555-0103', CURRENT_TIMESTAMP),
    (4, 'dave@example.com',  '+1-555-0104', CURRENT_TIMESTAMP),
    (5, 'eve@example.com',   '+1-555-0105', CURRENT_TIMESTAMP);