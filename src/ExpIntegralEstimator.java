import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ExpIntegralEstimator {

    public static final double EXACT_VALUE = Math.E - 1.0;

    public record IntegralRow(
            long n,
            int threads,
            double seqMs,
            double parMs,
            double speedup,
            double efficiency,
            double estSeq,
            double estPar,
            double absError
    ) { }

    public static void writeCsv(IntegralRow r, Path file) throws IOException {
        if (file.getParent() != null) {
            Files.createDirectories(file.getParent());
        }
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            w.println("n,threads,seq_ms,par_ms,speedup,efficiency,est_seq,est_par,abs_error");
            w.printf(
                    Locale.ROOT,
                    "%d,%d,%.4f,%.4f,%.4f,%.4f,%.8f,%.8f,%.8f%n",
                    r.n(),
                    r.threads(),
                    r.seqMs(),
                    r.parMs(),
                    r.speedup(),
                    r.efficiency(),
                    r.estSeq(),
                    r.estPar(),
                    r.absError()
            );
        }
    }

    private static final class PartialExpSum implements Callable<Double> {
        private final long samples;
        private final boolean seeded;
        private final long seed;

        PartialExpSum(long samples, boolean seeded, long seed) {
            this.samples = samples;
            this.seeded = seeded;
            this.seed = seed;
        }

        @Override
        public Double call() {
            Random rnd = seeded ? new Random(seed) : ThreadLocalRandom.current();
            double sum = 0.0;
            for (long i = 0; i < samples; i++) {
                double x = rnd.nextDouble();
                sum += Math.exp(x);
            }
            return sum;
        }
    }

    public double estimateSequential(SimulationConfig config) {
        long n = config.getTotalPoints();
        Random rnd = config.isSeeded()
                ? new Random(config.getBaseSeed())
                : ThreadLocalRandom.current();

        double sum = 0.0;
        for (long i = 0; i < n; i++) {
            double x = rnd.nextDouble();
            sum += Math.exp(x);
        }
        return sum / n;
    }

    public double estimateParallel(SimulationConfig config) {
        long n = config.getTotalPoints();
        int tasks = (int) Math.min(config.getNumTasks(), n);
        long base = n / tasks;
        long rest = n % tasks;

        ExecutorService pool = Executors.newFixedThreadPool(config.getNumThreads());
        try {
            List<Future<Double>> futures = new ArrayList<>();
            for (int i = 0; i < tasks; i++) {
                long share = base + (i < rest ? 1 : 0);
                futures.add(pool.submit(new PartialExpSum(
                        share,
                        config.isSeeded(),
                        config.getBaseSeed() + i
                )));
            }

            double totalSum = 0.0;
            for (Future<Double> f : futures) {
                totalSum += f.get();
            }
            return totalSum / n;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting for integral tasks", e);
        } catch (ExecutionException e) {
            throw new IllegalStateException("An integral worker task failed", e.getCause());
        } finally {
            pool.shutdownNow();
            try {
                pool.awaitTermination(5, TimeUnit.SECONDS);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    public IntegralRow runExperiment(long n, int threads, int runs, long baseSeed) {
        System.out.printf(
                Locale.ROOT,
                "Integral of e^x on [0,1] (exact = %.6f)%n",
                EXACT_VALUE
        );
        System.out.printf(
                "%-12s %-8s %-10s %-10s %-9s %-11s %-10s %-10s %-10s%n",
                "N", "threads", "seq(ms)", "par(ms)", "speedup", "efficiency",
                "est(seq)", "est(par)", "|error|"
        );

        SimulationConfig warm = new SimulationConfig(
                Math.min(n, 1_000_000), threads, threads, baseSeed
        );
        estimateSequential(warm);
        estimateParallel(warm);

        double[] seqTime = new double[runs];
        double[] parTime = new double[runs];
        double[] seqEst = new double[runs];
        double[] parEst = new double[runs];
        double[] parErr = new double[runs];

        for (int r = 0; r < runs; r++) {
            SimulationConfig cfg = new SimulationConfig(
                    n, threads, threads, SimulationConfig.seedForRun(baseSeed, r)
            );

            long t0 = System.nanoTime();
            double sVal = estimateSequential(cfg);
            seqTime[r] = (System.nanoTime() - t0) / 1_000_000.0;

            long t1 = System.nanoTime();
            double pVal = estimateParallel(cfg);
            parTime[r] = (System.nanoTime() - t1) / 1_000_000.0;

            seqEst[r] = sVal;
            parEst[r] = pVal;
            parErr[r] = Math.abs(pVal - EXACT_VALUE);
        }

        double seqMs = Statistics.mean(seqTime);
        double parMs = Statistics.mean(parTime);
        double speedup = seqMs / parMs;

        IntegralRow row = new IntegralRow(
                n,
                threads,
                seqMs,
                parMs,
                speedup,
                speedup / threads,
                Statistics.mean(seqEst),
                Statistics.mean(parEst),
                Statistics.mean(parErr)
        );

        System.out.printf(
                Locale.ROOT,
                "%-,12d %-8d %-10.2f %-10.2f %-9.2f %-11.2f %-10.6f %-10.6f %-10.2e%n",
                row.n(),
                row.threads(),
                row.seqMs(),
                row.parMs(),
                row.speedup(),
                row.efficiency(),
                row.estSeq(),
                row.estPar(),
                row.absError()
        );

        return row;
    }
}