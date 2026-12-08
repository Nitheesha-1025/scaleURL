package com.scaleurl.ratelimit;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.scaleurl.url.CreateUrlResponse;
import com.scaleurl.url.UrlController;
import com.scaleurl.url.UrlService;
import com.scaleurl.web.RestExceptionHandler;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UrlController.class)
@Import({RestExceptionHandler.class, RateLimitWebConfig.class, CreateUrlRateLimitInterceptor.class})
class CreateUrlRateLimitWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private RateLimiter rateLimiter;

    @Test
    void requestInsideTheLimitCreatesTheUrl() throws Exception {
        when(rateLimiter.acquire("203.0.113.10")).thenReturn(RateLimitDecision.allow());
        when(urlService.create(any())).thenReturn(new CreateUrlResponse("Ab3Xy9", "http://localhost:8080/Ab3Xy9"));

        mockMvc.perform(post("/api/v1/urls")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.10");
                            return request;
                        })
                        .header("X-Forwarded-For", "198.51.100.20")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/page\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortCode").value("Ab3Xy9"));

        verify(urlService).create(any());
        verify(rateLimiter).acquire("203.0.113.10");
    }

    @Test
    void requestOverTheLimitReturnsRetryAfter() throws Exception {
        when(rateLimiter.acquire(anyString())).thenReturn(new RateLimitDecision(false, Duration.ofSeconds(42)));

        mockMvc.perform(post("/api/v1/urls")
                        .with(request -> {
                            request.setRemoteAddr("203.0.113.10");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/page\"}"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().string(HttpHeaders.RETRY_AFTER, "42"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.message").value("Too many requests"))
                .andExpect(jsonPath("$.fieldErrors").isEmpty())
                .andExpect(content().string(not(containsString("Redis"))));

        verify(urlService, never()).create(any());
    }

    @Test
    void unavailableLimiterDoesNotExposeInternalDetails() throws Exception {
        when(rateLimiter.acquire(anyString())).thenThrow(new RateLimitUnavailableException());

        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/page\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.message").value("The request could not be completed"))
                .andExpect(content().string(not(containsString("Redis"))));

        verify(urlService, never()).create(any());
    }

    @Test
    void unexpectedFailureHidesTheExceptionText() throws Exception {
        when(rateLimiter.acquire(anyString())).thenReturn(RateLimitDecision.allow());
        when(urlService.create(any())).thenThrow(new IllegalStateException(
                "password=secret jdbc:postgresql://localhost/scaleurl"
        ));

        mockMvc.perform(post("/api/v1/urls")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"originalUrl\":\"https://example.com/page\"}"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("The request could not be completed"))
                .andExpect(content().string(not(containsString("password"))))
                .andExpect(content().string(not(containsString("jdbc"))));
    }
}
