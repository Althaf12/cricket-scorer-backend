package com.eternivity.cricketscorer.controller;

import com.eternivity.cricketscorer.dto.ImportDto;
import com.eternivity.cricketscorer.security.CurrentUser;
import com.eternivity.cricketscorer.service.ImportService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/import")
public class ImportController {

    private final ImportService service;

    public ImportController(ImportService service) {
        this.service = service;
    }

    @PostMapping
    public List<ImportDto.Result> run(@CurrentUser String userId, @Valid @RequestBody ImportDto.Request request) {
        return service.run(userId, request);
    }
}
