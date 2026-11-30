package fr.coloc.api.reminder;

import java.util.List;

import org.springframework.stereotype.Service;

@Service
public class ReminderService {

    private final ReminderRepository repository;

    public ReminderService(ReminderRepository repository) {
        this.repository = repository;
    }

    public List<String> findAll() {
        return repository.findAll();
    }
}
