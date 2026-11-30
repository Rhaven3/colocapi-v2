package fr.coloc.api.features.reminder;

import java.util.List;

import fr.coloc.api.features.reminder.models.Reminder;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Reminders", description = "Rappels de vie commune")
@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService service;

    public ReminderController(ReminderService service) {
        this.service = service;
    }

    @Operation(summary = "Liste des rappels")
    @GetMapping
    public List<Reminder> findAll() {
        return service.findAll();
    }
}
