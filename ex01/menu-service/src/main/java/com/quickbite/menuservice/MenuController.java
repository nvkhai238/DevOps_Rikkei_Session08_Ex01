package com.quickbite.menuservice;

import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MenuController {

    @GetMapping("/api/menu/ping")
    public Map<String, String> ping() {
        return Map.of("service", "menu-service", "status", "UP");
    }
}
