package org.remus.giteabot.ai;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class FallbackAiClientTest {

    private static final String OK = "{\"summary\":\"s\",\"findings\":[]}";

    @Test
    void aGoodPrimaryAnswerNeverTouchesTheFallback() {
        AiClient primary = mock(AiClient.class);
        AiClient fb = mock(AiClient.class);
        when(primary.submitReviewPrompt("sys", null, "u")).thenReturn(OK);
        assertEquals(OK, new FallbackAiClient(primary, () -> fb, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
        verify(fb, never()).submitReviewPrompt(any(), any(), any());
    }

    @Test
    void anEmptyAnswerRetriesOnceWithTheFallback() {
        AiClient primary = mock(AiClient.class);
        AiClient fb = mock(AiClient.class);
        when(primary.submitReviewPrompt(anyString(), any(), anyString()))
                .thenReturn("Unable to generate review - provider returned an error (Network connection lost.).");
        when(fb.submitReviewPrompt("sys", null, "u")).thenReturn(OK);
        assertEquals(OK, new FallbackAiClient(primary, () -> fb, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
    }

    @Test
    void anErrorRetriesWithTheFallback() {
        AiClient primary = mock(AiClient.class);
        AiClient fb = mock(AiClient.class);
        when(primary.submitReviewPrompt(anyString(), any(), anyString())).thenThrow(new RuntimeException("402"));
        when(fb.submitReviewPrompt("sys", null, "u")).thenReturn(OK);
        assertEquals(OK, new FallbackAiClient(primary, () -> fb, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
    }

    @Test
    void aHangingPrimaryTimesOutAndTheFallbackAnswers() {
        AiClient primary = mock(AiClient.class);
        AiClient fb = mock(AiClient.class);
        when(primary.submitReviewPrompt(anyString(), any(), anyString())).thenAnswer(inv -> {
            Thread.sleep(10_000);
            return OK;
        });
        when(fb.submitReviewPrompt("sys", null, "u")).thenReturn("fallback");
        assertEquals("fallback",
                new FallbackAiClient(primary, () -> fb, Duration.ofMillis(200)).submitReviewPrompt("sys", null, "u"));
    }

    @Test
    void noFallbackKeepsThePrimaryResultOrError() {
        AiClient primary = mock(AiClient.class);
        when(primary.submitReviewPrompt(anyString(), any(), anyString())).thenReturn("Unable to generate review - x");
        assertEquals("Unable to generate review - x",
                new FallbackAiClient(primary, () -> null, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
        AiClient broken = mock(AiClient.class);
        when(broken.submitReviewPrompt(anyString(), any(), anyString())).thenThrow(new IllegalArgumentException("boom"));
        assertThrows(IllegalArgumentException.class,
                () -> new FallbackAiClient(broken, () -> null, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
    }

    @Test
    void theFallbackIsTriedOnlyOnce() {
        AiClient primary = mock(AiClient.class);
        AiClient fb = mock(AiClient.class);
        AtomicInteger calls = new AtomicInteger();
        when(primary.submitReviewPrompt(anyString(), any(), anyString())).thenReturn("");
        when(fb.submitReviewPrompt(anyString(), any(), anyString())).thenAnswer(inv -> {
            calls.incrementAndGet();
            return "Unable to generate review - empty response from AI.";
        });
        assertEquals("Unable to generate review - empty response from AI.",
                new FallbackAiClient(primary, () -> fb, Duration.ofSeconds(5)).submitReviewPrompt("sys", null, "u"));
        assertEquals(1, calls.get());
    }
}
