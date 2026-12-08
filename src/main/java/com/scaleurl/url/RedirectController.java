package com.scaleurl.url;

import java.net.URI;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.scaleurl.analytics.publish.ClickEventPublisher;
import com.scaleurl.analytics.publish.ClickEvents;

import jakarta.servlet.http.HttpServletRequest;

@RestController
public class RedirectController {

    private static final Logger log = LoggerFactory.getLogger(RedirectController.class);

    private final UrlService urlService;
    private final ClickEventPublisher clickEventPublisher;

    public RedirectController(UrlService urlService, ClickEventPublisher clickEventPublisher) {
        this.urlService = urlService;
        this.clickEventPublisher = clickEventPublisher;
    }

    @GetMapping("/{shortCode:[0-9A-Za-z]+}")
    public ResponseEntity<Void> redirect(@PathVariable String shortCode, HttpServletRequest request) {
        URI location = URI.create(urlService.resolveOriginalUrl(shortCode));
        publishClick(shortCode, request);
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }

    private void publishClick(String shortCode, HttpServletRequest request) {
        try {
            clickEventPublisher.publish(ClickEvents.from(shortCode, request));
        } catch (RuntimeException ex) {
            log.warn("event=click_publish_not_attempted exception={}", ex.getClass().getSimpleName());
        }
    }
}
