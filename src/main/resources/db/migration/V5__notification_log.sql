-- Notifications planifiées déjà envoyées (rappel quotidien des tâches) : une ligne par type, destinataire et jour.
-- Elle évite un double envoi après un redémarrage ou une double exécution du job.

create table notification_log (
    type       varchar(32)  not null,
    target_key varchar(100) not null,
    sent_on    date         not null,
    primary key (type, target_key, sent_on)
);
