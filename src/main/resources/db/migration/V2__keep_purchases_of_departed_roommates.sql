-- Départ définitif d'un colocataire : ses lots en stock et ses tickets sont conservés, sans colocataire
-- (l'historique des dépenses ne change pas). Ses tâches sont réassignées par l'application avant la suppression.

alter table product alter column buyer_id drop not null;
alter table product drop constraint product_buyer_id_fkey;
alter table product
    add constraint product_buyer_id_fkey foreign key (buyer_id) references roommate (id) on delete set null;

alter table receipt alter column roommate_id drop not null;
alter table receipt drop constraint receipt_roommate_id_fkey;
alter table receipt
    add constraint receipt_roommate_id_fkey foreign key (roommate_id) references roommate (id) on delete set null;
