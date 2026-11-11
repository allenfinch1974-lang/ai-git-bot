package org.remus.giteabot.ai;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.client.HttpClientErrorException;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

/**
 * NOCTRA: review calls retry ONCE with a fallback integration when the primary throws, runs past the call
 * timeout, or answers nothing (blank, or the clients' "Unable to generate ..." apology). Everything else
 * (chat, tool turns) goes to the primary untouched.
 *
 * <p>The fallback is looked up on every failure, so adding, changing or removing its row takes effect
 * without a restart. No fallback row: the primary's own result (or error) stands, as before.</p>
 */
@Slf4j
public class FallbackAiClient implements AiClient {

    /** The prefix every provider client puts on an answer that carries no review. */
    static final String EMPTY_ANSWER_PREFIX = "Unable to generate ";

    private final AiClient primary;
    private final Supplier<AiClient> fallback;
    private final Duration callTimeout;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    public FallbackAiClient(AiClient primary, Supplier<AiClient> fallback, Duration callTimeout) {
        this.primary = primary;
        this.fallback = fallback;
        this.callTimeout = callTimeout == null || callTimeout.isZero() || callTimeout.isNegative()
                ? Duration.ofMinutes(15) : callTimeout;
    }

    @Override
    public String submitReviewPrompt(String systemPrompt, String modelOverride, String userMessage) {
        String answer = null;
        RuntimeException error = null;
        try {
            answer = timed(() -> primary.submitReviewPrompt(systemPrompt, modelOverride, userMessage));
            if (!isEmptyAnswer(answer)) {
                return answer;
            }
        } catch (RuntimeException e) {
            error = e;
        }
        AiClient fb = fallback.get();
        if (fb == null) {
            if (error != null) {
                throw error;
            }
            return answer;
        }
        String why = error != null ? error.getClass().getSimpleName() + ": " + error.getMessage()
                : "empty answer: " + firstLine(answer);
        log.warn("Review call on {} failed ({}); retrying once with fallback {}", primary.getModel(), why,
                fb.getModel());
        return timed(() -> fb.submitReviewPrompt(systemPrompt, null, userMessage));
    }

    static boolean isEmptyAnswer(String answer) {
        return answer == null || answer.isBlank() || answer.strip().startsWith(EMPTY_ANSWER_PREFIX);
    }

    private <T> T timed(Supplier<T> call) {
        String session = AiAuditContext.getSessionId();
        Integer round = AiAuditContext.getRound();
        Future<T> f = executor.submit(() -> {
            AiAuditContext.setSessionId(session);   // the audit log keeps the caller's session and round
            if (round != null) {
                AiAuditContext.setRound(round);
            }
            try {
                return call.get();
            } finally {
                AiAuditContext.clear();
            }
        });
        try {
            return f.get(callTimeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            f.cancel(true);
            throw new IllegalStateException("AI call timed out after " + callTimeout.toSeconds() + " s", e);
        } catch (InterruptedException e) {
            f.cancel(true);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("interrupted while waiting for the AI call", e);
        } catch (ExecutionException e) {
            Throwable c = e.getCause();
            if (c instanceof RuntimeException re) {
                throw re;
            }
            if (c instanceof Error err) {
                throw err;
            }
            throw new IllegalStateException(c);
        }
    }

    private static String firstLine(String s) {
        if (s == null) {
            return "(none)";
        }
        String t = s.strip();
        int nl = t.indexOf('\n');
        t = nl < 0 ? t : t.substring(0, nl);
        return t.length() > 200 ? t.substring(0, 200) : t;
    }

    @Override
    public String chat(List<AiMessage> conversationHistory, String newUserMessage,
                       String systemPrompt, String modelOverride) {
        return primary.chat(conversationHistory, newUserMessage, systemPrompt, modelOverride);
    }

    @Override
    public String chat(List<AiMessage> conversationHistory, String newUserMessage,
                       String systemPrompt, String modelOverride, Integer maxTokensOverride) {
        return primary.chat(conversationHistory, newUserMessage, systemPrompt, modelOverride, maxTokensOverride);
    }

    @Override
    public ChatTurn chatWithTools(List<AiMessage> conversationHistory, String newUserMessage,
                                  List<ToolDescriptor> tools, String systemPrompt, String modelOverride,
                                  Integer maxTokensOverride) {
        return primary.chatWithTools(conversationHistory, newUserMessage, tools, systemPrompt, modelOverride,
                maxTokensOverride);
    }

    @Override
    public boolean supportsNativeTools() {
        return primary.supportsNativeTools();
    }

    @Override
    public boolean isPromptTooLongError(HttpClientErrorException e) {
        return primary.isPromptTooLongError(e);
    }

    @Override
    public boolean isProviderUnavailableError(Throwable error) {
        return primary.isProviderUnavailableError(error);
    }

    @Override
    public void reportError(Throwable error) {
        primary.reportError(error);
    }

    @Override
    public String getModel() {
        return primary.getModel();
    }
}
