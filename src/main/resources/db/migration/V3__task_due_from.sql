-- Tâche passée au colocataire suivant avant la réinitialisation planifiée : elle n'est à faire qu'à partir de la
-- prochaine réinitialisation de sa récurrence. null : à faire dès maintenant.

alter table task add column due_from timestamptz;
