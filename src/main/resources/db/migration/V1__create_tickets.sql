CREATE TABLE screening_seats (
    screening_id bigint NOT NULL,
    seat_number text NOT NULL,
    PRIMARY KEY (screening_id, seat_number)
);

CREATE TABLE tickets (
    id bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    screening_id bigint NOT NULL,
    seat_number text NOT NULL,
    customer_email text NOT NULL,
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'REFUNDED')),
    CONSTRAINT fk_ticket_seat FOREIGN KEY (screening_id, seat_number)
        REFERENCES screening_seats (screening_id, seat_number)
);

CREATE UNIQUE INDEX uq_active_ticket_seat ON tickets (screening_id, seat_number)
    WHERE status = 'ACTIVE';

INSERT INTO screening_seats (screening_id, seat_number)
VALUES (1, 'A1'), (1, 'A2'), (1, 'A3');
