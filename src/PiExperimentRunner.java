import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PiExperimentRunner {

    public record Row(
            long n,
            int threads,
            double seqMs,
            double parMs,
            double speedup,
            double efficiency,
            double piSeq,
            double piPar,
            double stdPi,
            double absError
    ) {

}

    private static final int WARMUPS = 2;
    private final PiEstimator sequential = new SequentialPiEstimator();
    private final PiEstimator parallel = new ParallelPiEstimator();
    private final int runs;
    private final long baseSeed;

    public PiExperimentRunner(int runs, long baseSeed) {

        if (runs < 1) {

            throw new IllegalArgumentException("runs must be >= 1");
        }

        this.runs = runs;

        this.baseSeed = baseSeed;
    }

    private EstimationResult measure(
            PiEstimator estimator,
            SimulationConfig cfg,
            int threads
    ) {

        long start = System.nanoTime();

        double pi = estimator.estimatePi(cfg);

        long time = System.nanoTime() - start;

        return new EstimationResult(
                pi,
                time,
                cfg.getTotalPoints(),
                threads
        );
    }

    public List<Row> run(long[] ns, int[] threadCounts) {

        List<Row> rows = new ArrayList<>();

        System.out.printf(
                "%-12s %-8s %-10s %-10s %-9s %-11s %-10s %-10s %-10s %-10s%n",
                "N",
                "threads",
                "seq(ms)",
                "par(ms)",
                "speedup",
                "efficiency",
                "pi(seq)",
                "pi(par)",
                "std",
                "|error|"
        );

        for (long n : ns) {

            for (int t : threadCounts) {

                SimulationConfig warm = new SimulationConfig(
                        Math.min(n, 1_000_000),
                        t,
                        t,
                        baseSeed
                );

                for (int i = 0; i < WARMUPS; i++) {

                    sequential.estimatePi(warm);

                    parallel.estimatePi(warm);
                }

                double[] seqTime = new double[runs];
                double[] parTime = new double[runs];
                double[] seqPi = new double[runs];
                double[] parPi = new double[runs];
                double[] parErr = new double[runs];

                for (int r = 0; r < runs; r++) {

                    SimulationConfig cfg = new SimulationConfig(
                            n,
                            t,
                            t,
                            SimulationConfig.seedForRun(baseSeed, r)
                    );

                    EstimationResult s = measure(
                            sequential,
                            cfg,
                            1
                    );

                    EstimationResult p = measure(
                            parallel,
                            cfg,
                            t
                    );

                    seqTime[r] = s.getTimeMillis();
                    parTime[r] = p.getTimeMillis();
                    seqPi[r] = s.getPiEstimate();
                    parPi[r] = p.getPiEstimate();
                    parErr[r] = p.getAbsError();
                }

                double seqMs = Statistics.mean(seqTime);
                double parMs = Statistics.mean(parTime);
                double speedup = seqMs / parMs;

                Row row = new Row(
                        n,
                        t,
                        seqMs,
                        parMs,
                        speedup,
                        speedup / t,
                        Statistics.mean(seqPi),
                        Statistics.mean(parPi),
                        Statistics.stdDev(parPi),
                        Statistics.mean(parErr)
                );

                rows.add(row);

                System.out.printf(
                        Locale.ROOT,
                        "%-,12d %-8d %-10.2f %-10.2f %-9.2f %-11.2f %-10.6f %-10.6f %-10.2e %-10.2e%n",
                        n,
                        t,
                        row.seqMs(),
                        row.parMs(),
                        row.speedup(),
                        row.efficiency(),
                        row.piSeq(),
                        row.piPar(),
                        row.stdPi(),
                        row.absError()
                );

            }
        }

        return rows;
    }

    public static void writeCsv(List<Row> rows, Path file) throws IOException {

        if (file.getParent() != null) {

            Files.createDirectories(file.getParent());
        }

        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {

            w.println(
                    "n,threads,seq_ms,par_ms,speedup,efficiency,pi_seq,pi_par,std_pi,abs_error"
            );

            for (Row r : rows) {

                w.printf(
                        Locale.ROOT,
                        "%d,%d,%.4f,%.4f,%.4f,%.4f,%.8f,%.8f,%.8f,%.8f%n",
                        r.n(),
                        r.threads(),
                        r.seqMs(),
                        r.parMs(),
                        r.speedup(),
                        r.efficiency(),
                        r.piSeq(),
                        r.piPar(),
                        r.stdPi(),
                        r.absError()
                );
            }
        }
    }

}
