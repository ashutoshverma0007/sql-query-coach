package com.querycoach.controller;

import com.querycoach.dto.SchemaResponse;
import com.querycoach.service.SchemaService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes read-only database schema metadata (never row data) to the frontend.
 */
@RestController
@RequestMapping("/api/schema")
public class SchemaController {

    private final SchemaService schemaService;

    public SchemaController(SchemaService schemaService) {
        this.schemaService = schemaService;
    }

    @GetMapping
    public ResponseEntity<SchemaResponse> getSchema() {
        return ResponseEntity.ok(schemaService.getSchema());
    }
}
