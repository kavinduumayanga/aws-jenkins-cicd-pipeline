package com.deploypulse.controller;

import com.deploypulse.dto.ApplicationInfo;
import com.deploypulse.service.ApplicationInfoService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ApplicationInfoController {

    private final ApplicationInfoService service;

    public ApplicationInfoController(ApplicationInfoService service) {
        this.service = service;
    }

    @GetMapping("/api/info")
    public ApplicationInfo info() {
        return service.getInfo();
    }
}
