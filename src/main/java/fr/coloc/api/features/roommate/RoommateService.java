package fr.coloc.api.features.roommate;

import java.util.List;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import fr.coloc.api.features.roommate.models.CreateRoommateRequest;
import fr.coloc.api.features.roommate.models.Roommate;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import fr.coloc.api.features.roommate.models.UpdateRoommateRequest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RoommateService {

    private final RoommateRepository repository;
    private final ApplicationEventPublisher events;

    public RoommateService(RoommateRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    public List<Roommate> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(Roommate::from).toList();
    }

    public Roommate findById(int id) {
        return Roommate.from(getRoommate(id));
    }

    @Transactional
    public Roommate create(CreateRoommateRequest request) {
        RoommateEntity roommate =
                new RoommateEntity(repository.findNextId(), request.name(), request.initial(), request.color());
        return Roommate.from(repository.save(roommate));
    }

    /** Applique un JSON Merge Patch : seuls les champs présents dans la requête sont modifiés. */
    @Transactional
    public Roommate update(int id, UpdateRoommateRequest request) {
        RoommateEntity roommate = getRoommate(id);
        String name = request.getName();
        if (name != null) {
            roommate.rename(name);
        }
        String initial = request.getInitial();
        if (initial != null) {
            roommate.changeInitial(initial);
        }
        String color = request.getColor();
        if (color != null) {
            roommate.changeColor(color);
        }
        return Roommate.from(roommate);
    }

    /** Départ définitif d'un colocataire : les autres features sont prévenues par un {@link RoommateLeavingEvent}. */
    @Transactional
    public void delete(int id) {
        RoommateEntity roommate = getRoommate(id);
        events.publishEvent(new RoommateLeavingEvent(id));
        repository.delete(roommate);
    }

    /** Le colocataire existe : pour les autres features, sans l'exception de {@link #getReference}. */
    public boolean exists(int id) {
        return repository.existsById(id);
    }

    /** Identifiants des colocataires, triés (ordre de rotation des tâches). */
    public List<Integer> findAllIds() {
        return repository.findAll(Sort.by("id")).stream()
                .map(RoommateEntity::getId)
                .toList();
    }

    /**
     * Référence vers un colocataire existant, pour l'associer à une autre entité.
     *
     * @throws UnknownReferenceException si le colocataire n'existe pas (422)
     */
    public RoommateEntity getReference(int id) {
        if (!repository.existsById(id)) {
            throw new UnknownReferenceException("Le colocataire n°" + id + " n'existe pas");
        }
        return repository.getReferenceById(id);
    }

    private RoommateEntity getRoommate(int id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Colocataire n°" + id + " introuvable"));
    }
}
