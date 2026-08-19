package com.example.demo.site;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class SiteService {

    private final SiteRepository siteRepository;

    public List<Site> getAllSites() {
        return siteRepository.findAll();
    }

    public Site getSite(Long id) {
        return siteRepository.findById(id)
                .orElseThrow(() -> new com.example.demo.exception.SiteNotFoundException(id));
    }

    @Transactional
    public Site addSite(Site site) {
        return siteRepository.save(site);
    }
}
