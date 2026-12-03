package fr.coloc.api.features.reminder;

import java.util.List;

import fr.coloc.api.common.error.NotFoundException;
import fr.coloc.api.features.reminder.models.CreateReminderRequest;
import fr.coloc.api.features.reminder.models.Reminder;
import fr.coloc.api.features.reminder.models.ReminderEntity;
import fr.coloc.api.features.reminder.models.UpdateReminderRequest;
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

    public Reminder findById(int id) {
        return Reminder.from(getReminder(id));
    }

    @Transactional
    public Reminder create(CreateReminderRequest request) {
        return Reminder.from(repository.save(new ReminderEntity(repository.findNextId(), request.text())));
    }

    /** Applique un JSON Merge Patch : seuls les champs présents dans la requête sont modifiés. */
    @Transactional
    public Reminder update(int id, UpdateReminderRequest request) {
        ReminderEntity reminder = getReminder(id);
        String text = request.getText();
        if (text != null) {
            reminder.changeText(text);
        }
        return Reminder.from(reminder);
    }

    @Transactional
    public void delete(int id) {
        repository.delete(getReminder(id));
    }

    private ReminderEntity getReminder(int id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Rappel n°" + id + " introuvable"));
    }
}
