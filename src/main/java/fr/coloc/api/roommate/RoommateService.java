package fr.coloc.api.roommate;

import java.util.List;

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
}
