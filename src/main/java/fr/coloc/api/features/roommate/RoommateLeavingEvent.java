package fr.coloc.api.features.roommate;

/**
 * Publié juste avant la suppression d'un colocataire, dans la même transaction : les features qui le référencent
 * (tâches assignées…) se mettent à jour sans que la feature {@code roommate} dépende d'elles.
 * Une exception levée par un écouteur annule la suppression.
 *
 * @param roommateId colocataire qui part ; il est encore présent en base pendant la publication
 */
public record RoommateLeavingEvent(int roommateId) {}
