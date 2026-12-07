package io.github.commentipaddon;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Component;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.extension.controller.Controller;
import run.halo.app.extension.controller.ControllerBuilder;
import run.halo.app.extension.controller.Reconciler;

@Component
public final class StoredCommentReconciler implements Reconciler<Reconciler.Request> {
    private final StoredLocationUpdater updater;
    private final ConcurrentHashMap<String,Integer> retries = new ConcurrentHashMap<>();
    public StoredCommentReconciler(StoredLocationUpdater updater) { this.updater = updater; }
    @Override public Result reconcile(Request request) {
        if (!updater.active()) return Result.doNotRetry();
        var outcome = updater.record(Comment.class, request.name(), Comment::getSpec, updater.config());
        if (outcome == StoredLocationUpdater.Outcome.UNRESOLVED && retries.size() < 10000
            && retries.merge(request.name(), 1, Integer::sum) <= 2)
            return Result.requeue(Duration.ofMinutes(2));
        retries.remove(request.name());
        return Result.doNotRetry();
    }
    @Override public Controller setupWith(ControllerBuilder builder) {
        return builder.extension(new Comment()).syncAllOnStart(false)
            .onUpdateMatcher(e -> false).onDeleteMatcher(e -> false).workerCount(2).build();
    }
}
