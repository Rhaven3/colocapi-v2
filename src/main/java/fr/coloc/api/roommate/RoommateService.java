package fr.coloc.api.roommate;

import java.util.List;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.common.error.UnknownReferenceException;
import org.springframework.stereotype.Service;

@Service
public class RoommateService {

    private final RoommateRepository repository;

    public RoommateService(RoommateRepository repository) {
        this.repository = repository;
    }

    public List<Roommate> findAll() {
        return repository.findAll();
    }

    public Roommate findById(int id) {
        return repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Colocataire n°" + id + " introuvable"));
    }

    public int count() {
        return findAll().size();
    }

    /** Vérifie qu'un colocataire référencé dans une requête existe, sinon 422. */
    public void requireExisting(int id) {
        if (!repository.existsById(id)) {
            throw new UnknownReferenceException("Le colocataire n°" + id + " n'existe pas");
        }
    }
}
