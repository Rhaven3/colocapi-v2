package fr.coloc.api.roommate;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/roommates")
public class RoommateController {

    private final RoommateService service;

    public RoommateController(RoommateService service) {
        this.service = service;
    }

    @GetMapping
    public List<Roommate> findAll() {
        return service.findAll();
    }
}
