package fr.coloc.api.features.roommate;

import java.util.List;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import fr.coloc.api.features.roommate.models.Roommate;
import fr.coloc.api.features.roommate.models.RoommateEntity;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class RoommateService {

    private final RoommateRepository repository;

    public RoommateService(RoommateRepository repository) {
        this.repository = repository;
    }

    public List<Roommate> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(Roommate::from).toList();
    }

    public Roommate findById(int id) {
        return repository
                .findById(id)
                .map(Roommate::from)
                .orElseThrow(() -> new NotFoundException("Colocataire n°" + id + " introuvable"));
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
}
