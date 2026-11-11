package org.remus.giteabot.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.time.Duration;

/**
 * NOCTRA: a second AI integration the review retries once with when the primary errors, times out or answers
 * nothing ("Unable to generate review ..."), instead of posting that apology as the review.
 *
 * <p>The fallback is the integration whose name is {@link #integrationName}. No such row means no fallback:
 * the review behaves exactly as before. The primary is never changed by this.</p>
 */
@Data
@Component
@ConfigurationProperties(prefix = "ai-fallback")
public class AiFallbackProperties {

    /** Name of the fallback {@code ai_integrations} row; blank switches the fallback off. */
    private String integrationName = "review-fallback";

    /** How long one review call may run (primary or fallback) before it counts as timed out. */
    private Duration callTimeout = Duration.ofMinutes(15);
}
