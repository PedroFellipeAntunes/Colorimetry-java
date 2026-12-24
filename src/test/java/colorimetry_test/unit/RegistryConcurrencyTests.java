package colorimetry_test.unit;

import colorimetry.registry.Registry;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Registry under concurrent use: registrations from many threads are all
 * kept while other threads read, and one entry registered by many threads
 * at once is added once.
 */
class RegistryConcurrencyTests {
    private static final int WRITERS = 8;
    private static final int READERS = 4;
    private static final int PER_WRITER = 500;

    @Test
    void concurrentRegisterAndRead() throws Exception {
        Registry<String> registry = new Registry<>("Entry", name -> name);
        ExecutorService pool = Executors.newFixedThreadPool(WRITERS + READERS);
        CountDownLatch start = new CountDownLatch(1);
        AtomicBoolean writing = new AtomicBoolean(true);
        Queue<Throwable> failures = new ConcurrentLinkedQueue<>();
        List<Future<?>> writers = new ArrayList<>();

        for (int w = 0; w < WRITERS; w++) {
            int writer = w;

            writers.add(pool.submit(() -> {
                await(start);

                try {
                    for (int i = 0; i < PER_WRITER; i++) {
                        registry.register(writer + ":" + i);
                    }
                } catch (RuntimeException e) {
                    failures.add(e);
                }
            }));
        }

        for (int r = 0; r < READERS; r++) {
            pool.submit(() -> {
                await(start);

                try {
                    while (writing.get()) {
                        int seen = 0;

                        for (String entry : registry.getEntries()) {
                            seen += entry.isEmpty() ? 0 : 1;
                        }

                        assertTrue(seen <= registry.size());
                        registry.contains("0:0");
                    }
                } catch (RuntimeException | AssertionError e) {
                    failures.add(e);
                }
            });
        }

        start.countDown();

        for (Future<?> writer : writers) {
            writer.get(60, TimeUnit.SECONDS);
        }

        writing.set(false);
        pool.shutdown();
        assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));

        assertTrue(failures.isEmpty(), () -> "failures: " + failures);
        assertEquals(WRITERS * PER_WRITER, registry.size());

        for (int w = 0; w < WRITERS; w++) {
            for (int i = 0; i < PER_WRITER; i++) {
                assertTrue(registry.contains(w + ":" + i), w + ":" + i);
            }
        }
    }

    @Test
    void sameEntryFromManyThreadsRegistersOnce() throws Exception {
        for (int round = 0; round < 200; round++) {
            Registry<String> registry = new Registry<>("Entry", name -> name);
            ExecutorService pool = Executors.newFixedThreadPool(WRITERS);
            CountDownLatch start = new CountDownLatch(1);
            AtomicInteger added = new AtomicInteger();
            AtomicInteger refused = new AtomicInteger();

            for (int w = 0; w < WRITERS; w++) {
                pool.submit(() -> {
                    await(start);

                    try {
                        registry.register("same");
                        added.incrementAndGet();
                    } catch (IllegalArgumentException e) {
                        refused.incrementAndGet();
                    }
                });
            }

            start.countDown();
            pool.shutdown();
            assertTrue(pool.awaitTermination(60, TimeUnit.SECONDS));

            assertEquals(1, added.get(), "round " + round);
            assertEquals(WRITERS - 1, refused.get(), "round " + round);
            assertEquals(1, registry.size(), "round " + round);
        }
    }

    /**
     * @param latch latch to wait on until all threads may start
     */
    private static void await(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
