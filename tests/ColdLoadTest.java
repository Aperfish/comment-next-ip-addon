package io.github.commentipaddon.internal.widget.iplocation;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

public final class ColdLoadTest {
    private static final String TAIWAN = "中国|台湾省|0|ISP|CN";
    private static final String ONLINE = "台湾·台北";
    private static final SplitIpEngine.Options OPTIONS = new SplitIpEngine.Options(
        true, "https://domestic/{ip}", "https://api.db-ip.com/v2/free/{ip}", 1440, 1000, true, true);

    private static void equal(Object expected, Object actual) {
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private static void await(CountDownLatch latch) throws InterruptedException {
        if (!latch.await(5, TimeUnit.SECONDS)) throw new AssertionError("Test latch timed out");
    }

    private static void concurrentColdLoad() throws Exception {
        int count = 24;
        CountDownLatch firstWave = new CountDownLatch(8);
        CountDownLatch laterLookups = new CountDownLatch(count - 8);
        CountDownLatch release = new CountDownLatch(1);
        AtomicInteger active = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        AtomicInteger calls = new AtomicInteger();
        SplitIpEngine engine = new SplitIpEngine(ip -> {
            int last = Integer.parseInt(ip.substring(ip.lastIndexOf('.') + 1));
            if (last > 8) laterLookups.countDown();
            return TAIWAN;
        });
        SplitIpEngine.Fetch client = (ip, template, timeout) -> {
            int concurrent = active.incrementAndGet();
            peak.accumulateAndGet(concurrent, Math::max);
            int call = calls.incrementAndGet();
            try {
                if (call <= 8) {
                    firstWave.countDown();
                    await(release);
                }
                return ONLINE;
            } finally {
                active.decrementAndGet();
            }
        };

        try (ExecutorService executor = Executors.newFixedThreadPool(count + 1)) {
            List<Future<String>> results = new ArrayList<>();
            try {
                for (int i = 1; i <= 8; i++) {
                    String ip = "8.8.4." + i;
                    results.add(executor.submit(() -> engine.resolve(ip, OPTIONS, client)));
                }
                await(firstWave);
                for (int i = 9; i <= count; i++) {
                    String ip = "8.8.4." + i;
                    results.add(executor.submit(() -> engine.resolve(ip, OPTIONS, client)));
                }
                await(laterLookups);
                results.add(executor.submit(() -> engine.resolve("8.8.4.9", OPTIONS, client)));
                // The eight online slots are occupied. The ninth request must wait instead of
                // completing immediately with the country-only offline record.
                try {
                    String premature = results.get(8).get(250, TimeUnit.MILLISECONDS);
                    throw new AssertionError("Cold load fell back before a slot was released: " + premature);
                } catch (TimeoutException expected) {
                    // The ninth request is queued.
                }
            } finally {
                release.countDown();
            }
            for (Future<String> result : results) equal(ONLINE, result.get(5, TimeUnit.SECONDS));
        }
        equal(count, calls.get());
        equal(8, peak.get());
        for (int i = 1; i <= count; i++) {
            equal(ONLINE, engine.resolve("8.8.4." + i, OPTIONS, (a,b,c) -> {
                throw new AssertionError("Successful online result was not cached");
            }));
        }
    }

    private static void transientFailure() {
        AtomicInteger requests = new AtomicInteger();
        SplitIpEngine engine = new SplitIpEngine(ip -> TAIWAN);
        equal(ONLINE, engine.resolve("8.8.8.8", OPTIONS, (ip, template, timeout) -> {
            if (requests.getAndIncrement() == 0) throw new RuntimeException(new TimeoutException("first connection timed out"));
            return ONLINE;
        }));
        equal(2, requests.get());

        AtomicInteger permanentFailures = new AtomicInteger();
        SplitIpEngine invalid = new SplitIpEngine(ip -> TAIWAN);
        equal("台湾", invalid.resolve("8.8.8.8", OPTIONS, (ip, template, timeout) -> {
            permanentFailures.incrementAndGet();
            throw new IllegalStateException("HTTP 429");
        }));
        equal(1, permanentFailures.get());
    }

    private static void saturatedQueueRecovers() throws Exception {
        var shortTimeout = new SplitIpEngine.Options(
            true, OPTIONS.domestic(), OPTIONS.foreign(), 1440, 500, true, true);
        var engine = new SplitIpEngine(ip -> TAIWAN);
        CountDownLatch started = new CountDownLatch(8);
        CountDownLatch release = new CountDownLatch(1);
        try (ExecutorService executor = Executors.newFixedThreadPool(9)) {
            List<Future<String>> holders = new ArrayList<>();
            try {
                for (int i = 1; i <= 8; i++) {
                    String ip = "8.8.4." + i;
                    holders.add(executor.submit(() -> engine.resolve(ip, shortTimeout, (a,b,c) -> {
                        started.countDown();
                        await(release);
                        return ONLINE;
                    })));
                }
                await(started);
                Future<String> queued = executor.submit(() -> engine.resolve("8.8.4.9", shortTimeout,
                    (a,b,c) -> { throw new AssertionError("A saturated queue granted an extra slot"); }));
                equal("台湾", queued.get(5, TimeUnit.SECONDS));
            } finally {
                release.countDown();
            }
            for (Future<String> holder : holders) equal(ONLINE, holder.get(5, TimeUnit.SECONDS));
        }
        // A queue-only fallback must not block an immediate retry once a slot is available.
        equal(ONLINE, engine.resolve("8.8.4.9", shortTimeout, (a,b,c) -> ONLINE));
    }

    private static void rateLimitIncludesRetry() {
        var options = new SplitIpEngine.Options(
            true, OPTIONS.domestic(), "http://ip-api.com/json/{ip}", 1440, 500, true, true);
        var engine = new SplitIpEngine(ip -> TAIWAN);
        AtomicInteger calls = new AtomicInteger();
        for (int i = 1; i <= 39; i++) {
            equal(ONLINE, engine.resolve("8.8.4." + i, options, (a,b,c) -> {
                calls.incrementAndGet();
                return ONLINE;
            }));
        }
        equal("台湾", engine.resolve("8.8.4.40", options, (a,b,c) -> {
            calls.incrementAndGet();
            throw new TimeoutException("last permitted query timed out");
        }));
        equal("台湾", engine.resolve("8.8.4.41", options, (a,b,c) -> {
            throw new AssertionError("Provider rate limit was exceeded");
        }));
        equal(40, calls.get());
    }

    public static void main(String[] args) throws Exception {
        concurrentColdLoad();
        transientFailure();
        saturatedQueueRecovers();
        rateLimitIncludesRetry();
        System.out.println("PASS cold load: 24 unique addresses, 8 concurrent requests, queued requests, duplicate coalescing, positive cache, transient retry, bounded queue recovery and provider rate limit.");
    }
}
