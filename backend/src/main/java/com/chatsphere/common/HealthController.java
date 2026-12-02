package com.chatsphere.common;

import com.chatsphere.common.dto.HealthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Public liveness/readiness endpoint; deliberately outside the JWT boundary. */
@RestController
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    @GetMapping(ApiPaths.HEALTH)
    public ResponseEntity<HealthResponse> health() {
        HealthResponse body = healthService.snapshot();
        return ResponseEntity
                .status(healthService.isHealthy(body) ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
                .body(body);
    }
}
