import java.io.IOException;
import java.io.PrintWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Convergence study: estimate pi for N = 10^3 ... 10^8 (several repeats each) and save it to a CSV.
 * The mean error should shrink like 1/sqrt(N).
 */
public class ConvergenceExperiment {

    public static void run(Path file, int threads, int repeats, long baseSeed) throws IOException {
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        PiEstimator parallel = new ParallelPiEstimator();
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(file))) {
            w.println("n,run,pi_estimate,abs_error");
            long n = 1_000;
            for (int exp = 3; exp <= 8; exp++, n *= 10) {
                double[] errors = new double[repeats];
                for (int r = 0; r < repeats; r++) {
                    SimulationConfig cfg = new SimulationConfig(n, threads, threads, SimulationConfig.seedForRun(baseSeed, r));
                    double pi = parallel.estimatePi(cfg);
                    errors[r] = Math.abs(pi - Math.PI);
                    w.printf(Locale.ROOT, "%d,%d,%.8f,%.8f%n", n, r, pi, errors[r]);
                }
                System.out.printf(Locale.ROOT, "N=10^%d  mean|error|=%.2e   (1/sqrt(N)=%.2e)%n",
                        exp, Statistics.mean(errors), 1.0 / Math.sqrt(n));
            }
        }
    }
}
