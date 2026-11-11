package org.remus.giteabot.repository.model;

/**
 * A pull-request review thread (a line comment and its replies), as needed to
 * follow up on earlier inline findings: whether it is resolved or outdated,
 * where it is anchored, and its first comment.
 *
 * @param id                provider thread id (GitHub GraphQL node id), used to resolve it
 * @param resolved          whether the thread is already resolved
 * @param outdated          whether the anchored code has since changed
 * @param path              file path the thread is anchored to
 * @param line              current line on the PR head (may be {@code null} when outdated)
 * @param firstCommentId    numeric id of the first comment (to reply to the thread)
 * @param firstCommentAuthor login of the first comment's author
 * @param firstCommentBody  body of the first comment
 * @param lastReplyAuthor   login of the latest reply's author, or {@code null} when the thread has no reply
 * @param lastReplyBody     body of the latest reply (e.g. a "Why not ..." answer), or {@code null}
 */
public record ReviewThread(String id, boolean resolved, boolean outdated, String path, Integer line,
                           Long firstCommentId, String firstCommentAuthor, String firstCommentBody,
                           String lastReplyAuthor, String lastReplyBody) {

    /** A thread without replies (or a provider that does not report them). */
    public ReviewThread(String id, boolean resolved, boolean outdated, String path, Integer line,
                        Long firstCommentId, String firstCommentAuthor, String firstCommentBody) {
        this(id, resolved, outdated, path, line, firstCommentId, firstCommentAuthor, firstCommentBody, null, null);
    }

    /** Whether someone answered on the thread after the finding was posted. */
    public boolean hasReply() {
        return lastReplyBody != null && !lastReplyBody.isBlank();
    }
}
