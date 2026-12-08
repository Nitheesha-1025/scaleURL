package com.scaleurl.url;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataRetrievalFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.scaleurl.analytics.ClickEvent;
import com.scaleurl.analytics.publish.ClickEventPublisher;
import com.scaleurl.web.RestExceptionHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(RedirectController.class)
@Import(RestExceptionHandler.class)
class RedirectControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UrlService urlService;

    @MockitoBean
    private ClickEventPublisher clickEventPublisher;

    @Test
    void redirectsExistingShortCode() throws Exception {
        when(urlService.resolveOriginalUrl("Ab3Xy9")).thenReturn("https://example.com/page");

        mockMvc.perform(get("/Ab3Xy9")
                        .header("User-Agent", "ScaleURL-Test")
                        .header("Referer", "https://example.com/from"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"));

        ArgumentCaptor<ClickEvent> event = ArgumentCaptor.forClass(ClickEvent.class);
        verify(clickEventPublisher).publish(event.capture());
        assertThat(event.getValue().eventId()).isNotNull();
        assertThat(event.getValue().shortCode()).isEqualTo("Ab3Xy9");
        assertThat(event.getValue().occurredAt()).isNotNull();
        assertThat(event.getValue().userAgent()).isEqualTo("ScaleURL-Test");
        assertThat(event.getValue().referrer()).isEqualTo("https://example.com/from");
    }

    @Test
    void returnsNotFoundForUnknownShortCode() throws Exception {
        when(urlService.resolveOriginalUrl("ZZZZZZ")).thenThrow(new ShortCodeNotFoundException());

        mockMvc.perform(get("/ZZZZZZ"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Short code was not found"));

        verify(clickEventPublisher, never()).publish(any());
    }

    @Test
    void hidesDatabaseErrors() throws Exception {
        when(urlService.resolveOriginalUrl("Ab3Xy9"))
                .thenThrow(new DataRetrievalFailureException("select * from urls failed"));

        mockMvc.perform(get("/Ab3Xy9"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.message").value("The request could not be completed"))
                .andExpect(content().string(not(containsString("select"))));

        verify(clickEventPublisher, never()).publish(any());
    }

    @Test
    void redirectSucceedsWhenPublishingFails() throws Exception {
        when(urlService.resolveOriginalUrl("Ab3Xy9")).thenReturn("https://example.com/page");
        doThrow(new IllegalStateException("broker down")).when(clickEventPublisher).publish(any());

        mockMvc.perform(get("/Ab3Xy9"))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "https://example.com/page"));
    }
}
