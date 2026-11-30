-- Schéma initial de l'API Coloc

create table roommate (
    id      integer      primary key,
    name    varchar(100) not null,
    initial varchar(4)   not null,
    color   varchar(50)  not null
);

create table product_category (
    id        integer      primary key,
    name      varchar(100) not null,
    unit      varchar(50)  not null,
    threshold integer      not null check (threshold >= 0)
);

create table receipt (
    id           uuid        primary key,
    -- Pas de clé étrangère : le lot acheté peut avoir été entièrement consommé (et supprimé) depuis
    product_id   uuid        not null,
    roommate_id  integer     not null references roommate (id),
    price_cents  integer     not null check (price_cents >= 0),
    purchased_at timestamptz not null
);

create index receipt_purchased_at_idx on receipt (purchased_at desc);
create index receipt_roommate_idx on receipt (roommate_id);

create table product (
    id           uuid        primary key,
    category_id  integer     not null references product_category (id),
    quantity     integer     not null check (quantity > 0),
    buyer_id     integer     not null references roommate (id),
    purchased_at timestamptz not null,
    receipt_id   uuid        references receipt (id)
);

create index product_category_idx on product (category_id, purchased_at);

create table task (
    id                    integer      primary key,
    name                  varchar(100) not null,
    description           varchar(500) not null default '',
    recurrence            varchar(20)  not null
        check (recurrence in ('DAILY', 'WEEKLY', 'BIWEEKLY', 'MONTHLY', 'QUARTERLY')),
    preferred_day_of_week integer      check (preferred_day_of_week between 1 and 7),
    assignee_id           integer      not null references roommate (id),
    done                  boolean      not null default false
);

create table reminder (
    id   integer      primary key,
    text varchar(500) not null
);
