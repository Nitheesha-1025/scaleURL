package com.scaleurl.url;

import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;

import com.scaleurl.config.ScaleUrlProperties;

@Service
public class UrlService {

    static final int MAX_ATTEMPTS = 5;

    private static final Logger log = LoggerFactory.getLogger(UrlService.class);

    private final UrlRepository urlRepository;
    private final ShortCodeGenerator shortCodeGenerator;
    private final ScaleUrlProperties properties;
    private final UrlCache urlCache;
    private final CacheMetrics cacheMetrics;

    public UrlService(
            UrlRepository urlRepository,
            ShortCodeGenerator shortCodeGenerator,
            ScaleUrlProperties properties,
            UrlCache urlCache,
            CacheMetrics cacheMetrics
    ) {
        this.urlRepository = urlRepository;
        this.shortCodeGenerator = shortCodeGenerator;
        this.properties = properties;
        this.urlCache = urlCache;
        this.cacheMetrics = cacheMetrics;
    }

    public CreateUrlResponse create(CreateUrlRequest request) {
        String originalUrl = request.originalUrl().trim();
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String shortCode = shortCodeGenerator.generate();
            if (urlRepository.existsByShortCode(shortCode)) {
                continue;
            }
            try {
                Url saved = urlRepository.saveAndFlush(new Url(originalUrl, shortCode));
                return new CreateUrlResponse(saved.getShortCode(), shortUrl(saved.getShortCode()));
            } catch (DataIntegrityViolationException ex) {
                if (!UniqueViolations.isUnique(ex)) {
                    throw ex;
                }
            }
        }
        throw new ShortCodeAllocationException();
    }

    public String resolveOriginalUrl(String shortCode) {
        if (!ShortCodeGenerator.isWellFormed(shortCode)) {
            throw new ShortCodeNotFoundException();
        }
        Optional<String> cached = readCache(shortCode);
        if (cached.isPresent()) {
            return cached.get();
        }
        String originalUrl = urlRepository.findByShortCode(shortCode)
                .map(Url::getOriginalUrl)
                .orElseThrow(ShortCodeNotFoundException::new);
        writeCache(shortCode, originalUrl);
        return originalUrl;
    }

    private Optional<String> readCache(String shortCode) {
        try {
            Optional<String> cached = urlCache.get(shortCode);
            if (cached != null && cached.isPresent()) {
                cacheMetrics.recordHit();
                return cached;
            }
            cacheMetrics.recordMiss();
            return Optional.empty();
        } catch (RuntimeException ex) {
            cacheMetrics.recordError();
            log.warn("event=redis_read_failed exception={}", ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    private void writeCache(String shortCode, String originalUrl) {
        try {
            urlCache.put(shortCode, originalUrl);
        } catch (RuntimeException ex) {
            log.warn("event=redis_write_failed exception={}", ex.getClass().getSimpleName());
        }
    }

    private String shortUrl(String shortCode) {
        String baseUrl = properties.baseUrl();
        if (baseUrl.endsWith("/")) {
            baseUrl = baseUrl.substring(0, baseUrl.length() - 1);
        }
        return baseUrl + "/" + shortCode;
    }
}
