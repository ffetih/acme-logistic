-- shipment-service owns this database: no other service reads or writes it (database per service).
CREATE SCHEMA shipment;

CREATE TABLE shipment.shipment (
    id                    uuid        PRIMARY KEY,
    version               integer     NOT NULL,
    -- One shipment per order: the last guard against a message delivered twice.
    order_id              uuid        NOT NULL UNIQUE,
    customer_code         varchar(3)  NOT NULL,
    dealer_code           varchar(16) NOT NULL,
    status                varchar(20) NOT NULL CHECK (status IN ('PLANNED')),
    placed_at             timestamptz NOT NULL,
    planned_delivery_date date        NOT NULL,
    created_at            timestamptz NOT NULL
);

CREATE INDEX shipment_dealer_idx ON shipment.shipment (dealer_code, created_at DESC);

CREATE TABLE shipment.shipment_line (
    shipment_id uuid        NOT NULL REFERENCES shipment.shipment (id) ON DELETE CASCADE,
    line_no     integer     NOT NULL,
    -- The order line's id from acme-ecommerce: ties order and delivery together for reporting.
    line_id     uuid        NOT NULL,
    sku         varchar(32) NOT NULL,
    quantity    integer     NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (shipment_id, line_no)
);
