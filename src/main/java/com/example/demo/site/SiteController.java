package com.example.demo.site;

import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import javax.validation.Valid;
import java.util.List;

@RestController
@RequestMapping("/api/sites")
@RequiredArgsConstructor
public class SiteController {

    private final SiteService siteService;

    @GetMapping
    public List<Site> getAllSites() {
        return siteService.getAllSites();
    }

    @GetMapping("/{id}")
    public Site getSite(@PathVariable Long id) {
        return siteService.getSite(id);
    }

    @PostMapping
    public ResponseEntity<Site> addSite(@Valid @RequestBody Site site) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(siteService.addSite(site));
    }
}
