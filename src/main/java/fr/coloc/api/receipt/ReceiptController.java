package fr.coloc.api.receipt;

import java.util.List;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/receipts")
public class ReceiptController {

    private final ReceiptService service;

    public ReceiptController(ReceiptService service) {
        this.service = service;
    }

    @GetMapping
    public List<Receipt> findAll() {
        return service.findAll();
    }

    /** Crée un ticket et renvoie la liste complète (comportement de la v1). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public List<Receipt> create(@Valid @RequestBody Receipt receipt) {
        return service.create(receipt);
    }
}
