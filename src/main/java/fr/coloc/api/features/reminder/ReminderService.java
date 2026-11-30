package fr.coloc.api.features.reminder;

import java.util.List;

import fr.coloc.api.features.reminder.models.Reminder;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ReminderService {

    private final ReminderRepository repository;

    public ReminderService(ReminderRepository repository) {
        this.repository = repository;
    }

    public List<Reminder> findAll() {
        return repository.findAll(Sort.by("id")).stream().map(Reminder::from).toList();
    }
}
