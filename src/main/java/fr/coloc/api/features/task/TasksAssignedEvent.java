package fr.coloc.api.features.task;

import java.util.Set;

/**
 * Publié dans la transaction qui donne des tâches à des colocataires : rotation (planifiée ou manuelle), création,
 * réassignation, départ d'un colocataire. Seuls comptent les vrais changements d'assigné.
 * <p>
 * Contrairement à {@link fr.coloc.api.features.roommate.RoommateLeavingEvent}, il est traité après le commit et en
 * asynchrone (notifications) : il ne part pas si la transaction est annulée, et son traitement ne peut pas faire
 * échouer la requête.
 *
 * @param roommateIds colocataires qui ont reçu au moins une tâche, non vide
 */
public record TasksAssignedEvent(Set<Integer> roommateIds) {

    public TasksAssignedEvent {
        roommateIds = Set.copyOf(roommateIds);
    }
}
