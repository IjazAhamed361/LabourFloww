package com.example.demo.exception;

import org.springframework.http.HttpStatus;

public class SiteNotFoundException extends ApiException {
    public SiteNotFoundException(Long siteId) {
        super(HttpStatus.NOT_FOUND, "SITE_NOT_FOUND",
                "Site not found with id: " + siteId);
    }
}
