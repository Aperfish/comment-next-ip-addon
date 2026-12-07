package io.github.commentipaddon;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Comparator;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.core.extension.content.Reply;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.controller.Controller;
import run.halo.app.extension.controller.ControllerBuilder;
import run.halo.app.extension.controller.Reconciler;

@Component
public final class StoredHistoryReconciler implements Reconciler<Reconciler.Request> {
    private final ExtensionClient client;
    private final StoredLocationUpdater updater;
    private String completed = "";
    public StoredHistoryReconciler(ExtensionClient client, StoredLocationUpdater updater) {
        this.client = client; this.updater = updater;
    }
    @Override public Result reconcile(Request request) {
        if (!StoredLocationUpdater.CONFIG.equals(request.name()) || !updater.active())
            return Result.doNotRetry();
        var config = updater.config();
        if (!StoredLocationUpdater.enabled(config) || config.path("historyRebuildBatch").asInt(0) <= 0) {
            completed = "";
            return Result.doNotRetry();
        }
        String revision = StoredLocationUpdater.revision(config);
        if (revision.equals(completed)) return Result.doNotRetry();
        int[] count = new int[3];
        try {
            if (!scan(Comment.class, Comment::getSpec, config, revision, count)
                || !scan(Reply.class, Reply::getSpec, config, revision, count)) return Result.doNotRetry();
            completed = revision;
            System.getLogger(getClass().getName()).log(System.Logger.Level.INFO,
                "Comment IP history rebuild: saved={0}, skipped={1}, unresolved={2}", count[0], count[1], count[2]);
            return Result.doNotRetry();
        } catch (RuntimeException e) {
            System.getLogger(getClass().getName()).log(System.Logger.Level.WARNING,
                "Comment IP history rebuild interrupted ({0}); retrying", e.getClass().getSimpleName());
            return Result.requeue(Duration.ofMinutes(2));
        }
    }
    private <E extends AbstractExtension> boolean scan(Class<E> type,
        Function<E, ? extends Comment.BaseCommentSpec> specOf, JsonNode config, String revision, int[] count) {
        // Sequential, paced lookup; stable ordering unaffected by annotation writes.
        for (int page = 1; ; page++) {
            var list = client.list(type, StoredLocationUpdater::live,
                Comparator.comparing(e -> e.getMetadata().getName()), page, 100);
            for (E e : list.getItems()) {
                if (Thread.currentThread().isInterrupted() || !updater.active()) return false;
                var latest = updater.config();
                // Stop if settings change mid-run (including API/translation values).
                if (!latest.equals(config)) return false;
                var outcome = updater.record(type, e.getMetadata().getName(), specOf, config);
                count[outcome.ordinal()]++;
                if (outcome != StoredLocationUpdater.Outcome.SKIPPED) {
                    String foreign = config.path("foreignApiUrlTemplate").asText("");
                    long delay = foreign.isBlank() || foreign.contains("ip-api.com") ? 1600 : 200;
                    try { Thread.sleep(delay); }
                    catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return false; }
                }
            }
            if (!list.hasNext()) return true;
        }
    }
    @Override public Controller setupWith(ControllerBuilder builder) {
        return builder.extension(new ConfigMap()).syncAllOnStart(true)
            .onAddMatcher(e -> StoredLocationUpdater.CONFIG.equals(e.getMetadata().getName()))
            .onUpdateMatcher(e -> StoredLocationUpdater.CONFIG.equals(e.getMetadata().getName()))
            .onDeleteMatcher(e -> false).workerCount(1).build();
    }
}
