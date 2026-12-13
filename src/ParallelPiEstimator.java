import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;


public class ParallelPiEstimator implements PiEstimator {


    private static final class HitCounter implements Callable<Long> {


        private final long samples;

        private final boolean seeded;

        private final long seed;


        HitCounter(long samples, boolean seeded, long seed) {

            this.samples = samples;

            this.seeded = seeded;

            this.seed = seed;
        }


        @Override
        public Long call() {

            Random rnd = seeded
                    ? new Random(seed)
                    : ThreadLocalRandom.current();

            return SequentialPiEstimator.countHits(samples, rnd);
        }

    }


    @Override
    public double estimatePi(SimulationConfig config) {

        long n = config.getTotalPoints();

        int tasks = (int) Math.min(config.getNumTasks(), n);

        long base = n / tasks;

        long rest = n % tasks;


        ExecutorService pool = Executors.newFixedThreadPool(
                config.getNumThreads()
        );


        try {

            List<Future<Long>> futures = new ArrayList<>();


            for (int i = 0; i < tasks; i++) {

                long share = base + (i < rest ? 1 : 0);

                futures.add(
                        pool.submit(
                                new HitCounter(
                                        share,
                                        config.isSeeded(),
                                        config.getBaseSeed() + i
                                )
                        )
                );
            }


            long totalHits = 0;


            for (Future<Long> f : futures) {

                totalHits += f.get();
            }


            return 4.0 * totalHits / n;

        } catch (InterruptedException e) {

            Thread.currentThread().interrupt();

            throw new IllegalStateException(
                    "Interrupted while waiting for tasks",
                    e
            );

        } catch (ExecutionException e) {

            throw new IllegalStateException(
                    "A worker task failed",
                    e.getCause()
            );

        } finally {

            pool.shutdownNow();


            try {

                pool.awaitTermination(5, TimeUnit.SECONDS);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();
            }
        }
    }


    @Override
    public String getName() {

        return "Parallel";
    }

}
