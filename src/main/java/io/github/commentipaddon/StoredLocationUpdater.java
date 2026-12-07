package io.github.commentipaddon;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.xhhao.comment.widget.iplocation.SplitIpEngine;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ExtensionClient;

@Component
public final class StoredLocationUpdater {
    static final String CONFIG = "comment-next-ip-addon-config";
    static final String LOCATION = "commentnext.xhhao.com/ip-location";
    static final String REVISION = "comment-next-ip-addon.aperfish.com/location-revision";
    private static final ObjectMapper JSON = new ObjectMapper();
    private final ExtensionClient client;
    private final AddonLifecycle lifecycle;

    public StoredLocationUpdater(ExtensionClient client, AddonLifecycle lifecycle) {
        this.client = client;
        this.lifecycle = lifecycle;
    }

    enum Outcome { SAVED, SKIPPED, UNRESOLVED }
    boolean active() { return lifecycle.usesStoredLocations(); }

    JsonNode config() {
        var raw = client.fetch(ConfigMap.class, CONFIG).map(ConfigMap::getData)
            .map(data -> data.get("ipLocation")).orElse("{}");
        try {
            var node = JSON.readTree(raw);
            return node != null && node.isObject() ? node : JsonNodeFactory.instance.objectNode();
        } catch (Exception e) { throw new IllegalStateException("Invalid addon settings"); }
    }

    static String revision(JsonNode config) {
        return "1.4.3-1:" + Math.max(0, config.path("historyRebuildBatch").asInt(0))
            + ":" + config.path("domesticDistrictEnabled").asBoolean(false);
    }

    static boolean enabled(JsonNode config) { return config.path("enabled").asBoolean(true); }

    <E extends AbstractExtension> Outcome record(Class<E> type, String name,
        Function<E, ? extends Comment.BaseCommentSpec> specOf, JsonNode config) {
        if (!active() || !enabled(config)) return Outcome.SKIPPED;
        return record(client, type, name, specOf, revision(config), ip -> {
            try {
                var resolved = lifecycle.resolveStored(ip, config).block(Duration.ofSeconds(100));
                return active() && config.equals(config()) ? resolved : null;
            }
            catch (RuntimeException e) { return new SplitIpEngine.Resolution("", false); }
        });
    }

    private static String ip(Comment.BaseCommentSpec spec) {
        return spec == null ? "" : SplitIpEngine.canonicalPublicIp(spec.getIpAddress());
    }
    static boolean live(AbstractExtension e) {
        return e.getMetadata() != null && e.getMetadata().getDeletionTimestamp() == null;
    }
    private static Map<String,String> annotations(AbstractExtension e) {
        var original = e.getMetadata().getAnnotations();
        return original == null ? Map.of() : original;
    }
    static String label(String raw) {
        if (raw == null) return "";
        var s = raw.strip().replaceAll("\\s+", " ");
        // Cut at a segment boundary when the modern host's 48-character limit is exceeded.
        if (s.length() > 48) {
            int split = s.lastIndexOf('·', 48);
            s = split > 0 ? s.substring(0, split) : s.substring(0, 48);
        }
        return s.matches("\\p{L}[\\p{L}\\p{M}\\p{Zs}\\p{Pd}.,'’·()]*") ? s : "";
    }
    private static boolean complete(AbstractExtension e, String revision) {
        var a = annotations(e);
        return revision.equals(a.get(REVISION)) && !label(a.get(LOCATION)).isEmpty();
    }

    static <E extends AbstractExtension> Outcome record(ExtensionClient client, Class<E> type,
        String name, Function<E, ? extends Comment.BaseCommentSpec> specOf, String revision,
        Function<String, SplitIpEngine.Resolution> lookup) {
        var first = client.fetch(type, name).orElse(null);
        if (first == null || !live(first) || complete(first, revision)) return Outcome.SKIPPED;
        String address = ip(specOf.apply(first));
        if (address.isEmpty()) return Outcome.SKIPPED;
        var result = lookup.apply(address);
        if (result == null) return Outcome.SKIPPED; // disabled or no active host
        String location = label(result.location());
        if (location.isEmpty()) return Outcome.UNRESOLVED;
        for (int attempt = 0; attempt < 4; attempt++) {
            var latest = client.fetch(type, name).orElse(null);
            if (latest == null || !live(latest) || !Objects.equals(address, ip(specOf.apply(latest)))
                || complete(latest, revision)) return Outcome.SKIPPED;
            var current = annotations(latest);
            String previous = label(current.get(LOCATION));
            // Failed/incomplete lookups must not destroy an existing good location.
            // A more detailed, same-prefix offline value can refine a legacy country/province.
            if (!result.online() && !previous.isEmpty() && !location.startsWith(previous + "·"))
                return Outcome.UNRESOLVED;
            // Never downgrade a previously more specific Taiwan label to country-only.
            if (location.equals("台湾") && previous.startsWith("台湾·")) return Outcome.UNRESOLVED;
            var changed = new HashMap<>(current);
            changed.put(LOCATION, location);
            if (result.online()) changed.put(REVISION, revision);
            else changed.remove(REVISION);
            if (changed.equals(current)) return Outcome.UNRESOLVED;
            latest.getMetadata().setAnnotations(changed);
            try {
                client.update(latest);
                return result.online() ? Outcome.SAVED : Outcome.UNRESOLVED;
            } catch (OptimisticLockingFailureException race) {
                if (attempt == 3) throw race;
            }
        }
        return Outcome.UNRESOLVED;
    }
}
