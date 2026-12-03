package org.remus.giteabot.review.inline;

import java.util.List;

/**
 * The model's structured answer for one diff (or one diff chunk).
 *
 * @param summary       short overall verdict, shown in the review's summary body
 * @param findings      line-anchored findings (validated later against the diff)
 * @param resolvedPrior ids of earlier bot findings the new commits fix (re-review only)
 * @param closedPrior   earlier bot findings that need no fix: withdrawn, or a why-not reply accepted
 */
public record StructuredReview(String summary, List<ReviewFinding> findings, List<String> resolvedPrior,
                               List<ClosedPrior> closedPrior) {

    /**
     * An earlier finding that needs no code change (re-review only).
     *
     * @param id     the prior finding's id (P1, P2 …)
     * @param reason {@link #WITHDRAWN} or {@link #WHY_NOT_ACCEPTED}
     * @param note   one line the bot replies with on the thread
     */
    public record ClosedPrior(String id, String reason, String note) {
        public static final String WITHDRAWN = "withdrawn";
        public static final String WHY_NOT_ACCEPTED = "why_not_accepted";

        public ClosedPrior {
            reason = WITHDRAWN.equals(reason) ? WITHDRAWN : WHY_NOT_ACCEPTED;
            note = note == null ? "" : note.strip();
        }
    }

    public StructuredReview(String summary, List<ReviewFinding> findings, List<String> resolvedPrior) {
        this(summary, findings, resolvedPrior, List.of());
    }

    public StructuredReview {
        summary = summary == null ? "" : summary.strip();
        findings = findings == null ? List.of() : List.copyOf(findings);
        resolvedPrior = resolvedPrior == null ? List.of() : List.copyOf(resolvedPrior);
        closedPrior = closedPrior == null ? List.of() : List.copyOf(closedPrior);
    }
}
