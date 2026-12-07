package io.github.commentipaddon;

import java.net.InetAddress;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;

@Component
public final class VisitorLocationEndpoint implements CustomEndpoint {
    private final AddonLifecycle lifecycle;

    public VisitorLocationEndpoint(AddonLifecycle lifecycle) {
        this.lifecycle = lifecycle;
    }

    @Override
    public GroupVersion groupVersion() {
        return new GroupVersion("api.comment-next-ip-addon.halo.run", "v1alpha1");
    }

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return RouterFunctions.route().GET("/visitor-location", this::visitorLocation).build();
    }

    private Mono<ServerResponse> visitorLocation(ServerRequest request) {
        InetAddress peer = request.remoteAddress().map(address -> address.getAddress()).orElse(null);
        String forwardedIp = request.headers().firstHeader("X-Real-IP");
        // No visitor-supplied IP parameter is accepted.
        return lifecycle.resolveVisitor(peer, forwardedIp).defaultIfEmpty("")
            .flatMap(location -> ServerResponse.ok()
                .header("Cache-Control", "private, no-store, max-age=0")
                .header("Content-Type", "application/json")
                .bodyValue(responseBody(location)));
    }

    static Map<String, String> responseBody(String location) {
        if (location == null || location.isBlank()) {
            return Map.of("status", "fail", "location", "", "country", "");
        }
        // A complete place label in the compatibility field avoids re-formatting by existing
        // ip-api-style consumers such as Whale Pet Live2D. The location field is the native API.
        return Map.of("status", "success", "location", location, "country", location);
    }
}
