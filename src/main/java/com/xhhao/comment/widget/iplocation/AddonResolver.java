package com.xhhao.comment.widget.iplocation;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import com.xhhao.comment.widget.network.CommentNextOutboundUriPolicy;
import java.net.InetAddress;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.function.Function;
import java.util.function.Supplier;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import run.halo.app.plugin.ReactiveSettingFetcher;

public final class AddonResolver implements AutoCloseable {
    private final ReactiveSettingFetcher settings;
    private final Function<String, Mono<String>> original;
    private final Supplier<Mono<?>> hostConfig;
    private final SplitIpEngine engine = new SplitIpEngine(new SplitIpEngine.Database());
    private final CommentNextIpLocationClient client =
        new CommentNextIpLocationClient(new CommentNextOutboundUriPolicy());

    // Network URI validation itself uses the shared boundedElastic scheduler. Keep blocking
    // location work on a separate bounded scheduler so a cold comment list cannot starve DNS.
    private final Scheduler resolverScheduler = Schedulers.newBoundedElastic(16, 256, "comment-ip-addon");
    private final Semaphore visitorRequests = new Semaphore(4);

    public AddonResolver(ReactiveSettingFetcher settings, Function<String, Mono<String>> original,
                         Supplier<Mono<?>> hostConfig) {
        this.settings = settings;
        this.original = original;
        this.hostConfig = hostConfig;
    }

    public Mono<String> resolve(String ip) {
        return hostConfig.get().flatMap(host -> {
            try {
                if (!(boolean) host.getClass().getMethod("isEnabled").invoke(host)) return Mono.just("");
            } catch (Exception e) {
                return Mono.just("");
            }
            return configuration().flatMap(config -> config.path("enabled").asBoolean(true)
                ? resolveConfigured(ip, config) : original.apply(ip));
        }).onErrorReturn("");
    }

    public Mono<String> resolveVisitor(InetAddress peer, String forwardedIp) {
        return configuration().flatMap(config -> {
            if (!config.path("enabled").asBoolean(true)
                || !config.path("visitorLocationEnabled").asBoolean(false)) return Mono.just("");
            String ip = VisitorAddress.resolve(peer, forwardedIp,
                config.path("visitorTrustProxyHeader").asBoolean(false));
            if (ip.isEmpty()) return Mono.just("");

            // Limit public requests independently of the shared eight online slots.
            return Mono.defer(() -> {
                if (!visitorRequests.tryAcquire()) return Mono.just("");
                try {
                    return resolveConfigured(ip, config).doFinally(signal -> visitorRequests.release());
                } catch (RuntimeException failure) {
                    visitorRequests.release();
                    throw failure;
                }
            });
        }).onErrorReturn("");
    }

    private Mono<JsonNode> configuration() {
        return settings.getValues().defaultIfEmpty(Map.of())
            .flatMap(values -> Mono.just(values.getOrDefault("ipLocation", JsonNodeFactory.instance.objectNode())));
    }

    public Mono<SplitIpEngine.Resolution> resolveStored(String ip, JsonNode config) {
        if (!config.path("enabled").asBoolean(true)) return Mono.empty();
        return hostConfig.get().flatMap(host -> {
            try {
                if (!(boolean) host.getClass().getMethod("isEnabled").invoke(host)) return Mono.empty();
            } catch (Exception e) {
                return Mono.empty();
            }
            return resolveConfiguredDetails(ip, config);
        }).onErrorResume(error -> Mono.empty());
    }

    private Mono<String> resolveConfigured(String ip, JsonNode config) {
        return resolveConfiguredDetails(ip, config).map(SplitIpEngine.Resolution::location);
    }

    private Mono<SplitIpEngine.Resolution> resolveConfiguredDetails(String ip, JsonNode config) {
        var options = new SplitIpEngine.Options(true,
            config.path("domesticApiUrlTemplate").asText(""),
            config.path("foreignApiUrlTemplate").asText(""),
            config.path("cacheMinutes").asInt(1440),
            config.path("timeoutMillis").asInt(3000),
            config.path("offlineFallback").asBoolean(true),
            config.path("domesticDistrictEnabled").asBoolean(false));

        return Mono.fromCallable(() -> {
            var result = engine.resolveWithSource(ip, options, (address, template, timeout) -> SplitIpEngine.parse(
                client.fetchLocation(address, template, timeout).block(timeout.plusMillis(250)),
                options.domesticDistrictEnabled()));
            var translated = SplitIpTranslator.translate(result.location(),
                config.path("translationUrl").asText(""),
                config.path("translationModel").asText(""),
                config.path("translationApiKey").asText(""));
            return new SplitIpEngine.Resolution(translated, result.online());
        }).subscribeOn(resolverScheduler).onErrorReturn(new SplitIpEngine.Resolution("", false));
    }

    @Override
    public void close() {
        resolverScheduler.dispose();
    }
}
