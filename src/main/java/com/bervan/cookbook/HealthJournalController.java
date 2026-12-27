package com.bervan.cookbook;

import com.bervan.cookbook.health.JournalService;
import com.bervan.cookbook.health.JournalService.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cook-book/journal")
public class HealthJournalController {
    private final JournalService service;

    public HealthJournalController(JournalService service) {
        this.service = service;
    }

    @GetMapping
    public Snapshot read() {
        return service.read();
    }

    @PutMapping
    public Snapshot save(@RequestBody Snapshot input) {
        return service.replace(input);
    }

    @PatchMapping
    public Receipt change(@RequestBody Change input) {
        return service.change(input);
    }
}
