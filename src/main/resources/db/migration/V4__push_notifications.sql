-- Abonnements Web Push : un par appareil (endpoint), rattaché au colocataire choisi sur l'appareil. Le départ d'un
-- colocataire supprime ses abonnements.

create table push_subscription (
    id              uuid          primary key,
    roommate_id     integer       not null references roommate (id) on delete cascade,
    endpoint        varchar(2048) not null unique,
    p256dh          varchar(100)  not null,
    auth            varchar(50)   not null,
    created_at      timestamptz   not null,
    last_success_at timestamptz
);

create index push_subscription_roommate_id_idx on push_subscription (roommate_id);

-- Notifications retenues pendant la plage calme (le soir et la nuit), envoyées à sa fin.
create table pending_notification (
    id          uuid          primary key,
    roommate_id integer       references roommate (id) on delete cascade, -- null : toute la coloc
    title       varchar(200)  not null,
    body        varchar(1000),
    url         varchar(500)  not null,
    tag         varchar(100),
    topic       varchar(32),
    ttl_seconds integer       not null check (ttl_seconds > 0),
    created_at  timestamptz   not null
);

-- une seule notification retenue par destinataire (0 : toute la coloc) et par topic : la plus récente remplace
-- l'ancienne, même quand deux requêtes la retiennent en même temps
create unique index pending_notification_recipient_topic_uidx
    on pending_notification (coalesce(roommate_id, 0), topic) where topic is not null;
