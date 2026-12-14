package com.deploypulse.controller;

import com.deploypulse.dto.RuntimeStatus;
import com.deploypulse.service.RuntimeStatusService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class RuntimeStatusController {

    private final RuntimeStatusService service;

    public RuntimeStatusController(RuntimeStatusService service) {
        this.service = service;
    }

    @GetMapping("/api/status")
    public RuntimeStatus status() {
        return service.getStatus();
    }
}
