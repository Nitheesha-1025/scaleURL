package com.scaleurl.url;

import java.sql.SQLException;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.redis.RedisConnectionFailureException;

import com.scaleurl.config.ScaleUrlProperties;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UrlServiceTest {

    @Mock
    private UrlRepository urlRepository;

    @Mock
    private ShortCodeGenerator shortCodeGenerator;

    @Mock
    private UrlCache urlCache;

    private SimpleMeterRegistry registry;

    private CacheMetrics cacheMetrics;

    private UrlService urlService;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        cacheMetrics = new CacheMetrics(registry);
        urlService = service(new ScaleUrlProperties("http://localhost:8080"));
    }

    @Test
    void createsUrlWithGeneratedCode() {
        when(shortCodeGenerator.generate()).thenReturn("Ab3Xy9");
        when(urlRepository.existsByShortCode("Ab3Xy9")).thenReturn(false);
        when(urlRepository.saveAndFlush(any(Url.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateUrlResponse response = urlService.create(new CreateUrlRequest("  https://example.com/page  "));

        assertThat(response.shortCode()).isEqualTo("Ab3Xy9");
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/Ab3Xy9");

        ArgumentCaptor<Url> saved = ArgumentCaptor.forClass(Url.class);
        verify(urlRepository).saveAndFlush(saved.capture());
        assertThat(saved.getValue().getOriginalUrl()).isEqualTo("https://example.com/page");
        assertThat(saved.getValue().getShortCode()).isEqualTo("Ab3Xy9");
        assertThat(saved.getValue().getCreatedAt()).isNotNull();
    }

    @Test
    void stripsTrailingSlashFromBaseUrl() {
        urlService = service(new ScaleUrlProperties("http://localhost:8080/"));
        when(shortCodeGenerator.generate()).thenReturn("Ab3Xy9");
        when(urlRepository.existsByShortCode("Ab3Xy9")).thenReturn(false);
        when(urlRepository.saveAndFlush(any(Url.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateUrlResponse response = urlService.create(new CreateUrlRequest("https://example.com/page"));

        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/Ab3Xy9");
    }

    @Test
    void retriesWhenGeneratedCodeAlreadyExists() {
        when(shortCodeGenerator.generate()).thenReturn("AAAAAA", "BBBBBB");
        when(urlRepository.existsByShortCode("AAAAAA")).thenReturn(true);
        when(urlRepository.existsByShortCode("BBBBBB")).thenReturn(false);
        when(urlRepository.saveAndFlush(any(Url.class))).thenAnswer(invocation -> invocation.getArgument(0));

        CreateUrlResponse response = urlService.create(new CreateUrlRequest("https://example.com/page"));

        assertThat(response.shortCode()).isEqualTo("BBBBBB");
        assertThat(response.shortUrl()).isEqualTo("http://localhost:8080/BBBBBB");
        verify(urlRepository, times(1)).saveAndFlush(any(Url.class));
    }

    @Test
    void retriesWhenDatabaseRejectsDuplicateShortCode() {
        when(shortCodeGenerator.generate()).thenReturn("AAAAAA", "BBBBBB");
        when(urlRepository.existsByShortCode(any())).thenReturn(false);
        when(urlRepository.saveAndFlush(any(Url.class)))
                .thenThrow(uniqueViolation())
                .thenAnswer(invocation -> invocation.getArgument(0));

        CreateUrlResponse response = urlService.create(new CreateUrlRequest("https://example.com/page"));

        assertThat(response.shortCode()).isEqualTo("BBBBBB");
        verify(urlRepository, times(2)).saveAndFlush(any(Url.class));
    }

    @Test
    void throwsWhenUniqueCodeCannotBeAllocated() {
        when(shortCodeGenerator.generate()).thenReturn("AAAAAA");
        when(urlRepository.existsByShortCode("AAAAAA")).thenReturn(true);

        assertThatThrownBy(() -> urlService.create(new CreateUrlRequest("https://example.com/page")))
                .isInstanceOf(ShortCodeAllocationException.class)
                .hasMessage("Could not allocate a unique short code");

        verify(urlRepository, times(UrlService.MAX_ATTEMPTS)).existsByShortCode("AAAAAA");
        verify(urlRepository, times(0)).saveAndFlush(any());
    }

    @Test
    void rethrowsNonUniqueIntegrityViolations() {
        when(shortCodeGenerator.generate()).thenReturn("Ab3Xy9");
        when(urlRepository.existsByShortCode("Ab3Xy9")).thenReturn(false);
        DataIntegrityViolationException failure = new DataIntegrityViolationException(
                "not null",
                new SQLException("null value", "23502")
        );
        when(urlRepository.saveAndFlush(any(Url.class))).thenThrow(failure);

        assertThatThrownBy(() -> urlService.create(new CreateUrlRequest("https://example.com/page")))
                .isSameAs(failure);
    }

    @Test
    void returnsCachedOriginalUrlWithoutQueryingPostgreSQL() {
        when(urlCache.get("Ab3Xy9")).thenReturn(Optional.of("https://example.com/page"));

        String originalUrl = urlService.resolveOriginalUrl("Ab3Xy9");

        assertThat(originalUrl).isEqualTo("https://example.com/page");
        verify(urlRepository, never()).findByShortCode(any());
        verify(urlCache, never()).put(any(), any());
        assertThat(lookup("hit")).isEqualTo(1);
        assertThat(lookup("miss")).isZero();
    }

    @Test
    void queriesPostgreSqlAndPopulatesCacheOnMiss() {
        when(urlCache.get("Ab3Xy9")).thenReturn(Optional.empty());
        when(urlRepository.findByShortCode("Ab3Xy9"))
                .thenReturn(Optional.of(new Url("https://example.com/page", "Ab3Xy9")));

        String originalUrl = urlService.resolveOriginalUrl("Ab3Xy9");

        assertThat(originalUrl).isEqualTo("https://example.com/page");
        verify(urlRepository).findByShortCode("Ab3Xy9");
        verify(urlCache).put("Ab3Xy9", "https://example.com/page");
        assertThat(lookup("miss")).isEqualTo(1);
        assertThat(lookup("hit")).isZero();
    }

    @Test
    void usesPostgreSqlWhenRedisReadFails() {
        when(urlCache.get("Ab3Xy9")).thenThrow(new RedisConnectionFailureException("redis down"));
        when(urlRepository.findByShortCode("Ab3Xy9"))
                .thenReturn(Optional.of(new Url("https://example.com/page", "Ab3Xy9")));

        String originalUrl = urlService.resolveOriginalUrl("Ab3Xy9");

        assertThat(originalUrl).isEqualTo("https://example.com/page");
        verify(urlRepository).findByShortCode("Ab3Xy9");
        verify(urlCache).put("Ab3Xy9", "https://example.com/page");
        assertThat(lookup("error")).isEqualTo(1);
        assertThat(lookup("miss")).isZero();
    }

    @Test
    void returnsOriginalUrlWhenRedisWriteFails() {
        when(urlCache.get("Ab3Xy9")).thenReturn(Optional.empty());
        when(urlRepository.findByShortCode("Ab3Xy9"))
                .thenReturn(Optional.of(new Url("https://example.com/page", "Ab3Xy9")));
        doThrow(new RedisConnectionFailureException("redis down"))
                .when(urlCache).put("Ab3Xy9", "https://example.com/page");

        String originalUrl = urlService.resolveOriginalUrl("Ab3Xy9");

        assertThat(originalUrl).isEqualTo("https://example.com/page");
    }

    @Test
    void rejectsUnknownShortCode() {
        when(urlCache.get("ZZZZZZ")).thenReturn(Optional.empty());
        when(urlRepository.findByShortCode("ZZZZZZ")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> urlService.resolveOriginalUrl("ZZZZZZ"))
                .isInstanceOf(ShortCodeNotFoundException.class)
                .hasMessage("Short code was not found");

        verify(urlCache, never()).put(any(), any());
    }

    @Test
    void rejectsMalformedShortCodeWithoutQueryingTheDatabase() {
        assertThatThrownBy(() -> urlService.resolveOriginalUrl("nope"))
                .isInstanceOf(ShortCodeNotFoundException.class);

        verify(urlRepository, never()).findByShortCode(any());
        verify(urlCache, never()).get(any());
    }

    private UrlService service(ScaleUrlProperties properties) {
        return new UrlService(urlRepository, shortCodeGenerator, properties, urlCache, cacheMetrics);
    }

    private double lookup(String result) {
        return registry.counter("scaleurl.cache.lookups", "result", result).count();
    }

    private static DataIntegrityViolationException uniqueViolation() {
        return new DataIntegrityViolationException(
                "could not execute statement",
                new SQLException("duplicate key", "23505")
        );
    }
}
