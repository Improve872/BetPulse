package com.betpulse.sports;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/api/sports/dota")
public class DotaSeriesController {
    private final DotaSeriesService service;
    public DotaSeriesController(DotaSeriesService service) { this.service=service; }
    @GetMapping("/fixtures") public SportsDtos.FixturesResponse fixtures() { return service.fixtures(); }
}
