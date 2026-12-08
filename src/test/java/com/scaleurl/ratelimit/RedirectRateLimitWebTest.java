package com.scaleurl.ratelimit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.scaleurl.analytics.publish.ClickEventPublisher;
import com.scaleurl.url.RedirectController;
import com.scaleurl.url.UrlService;
import com.scaleurl.web.RestExceptionHandler;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RedirectController.class)
@Import({RestExceptionHandler.class, RateLimitWebConfig.class, CreateUrlRateLimitInterceptor.class})
class RedirectRateLimitWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private ClickEventPublisher clickEventPublisher;

    @MockitoBean
    private RateLimiter rateLimiter;

    @Test
    void successfulRedirectIsNotRateLimited() throws Exception {
        when(urlService.resolveOriginalUrl("Ab3Xy9")).thenReturn("https://example.com/page");

        mockMvc.perform(get("/Ab3Xy9"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"));

        verify(rateLimiter, never()).acquire(anyString());
        verify(clickEventPublisher).publish(org.mockito.ArgumentMatchers.any());
    }
}
