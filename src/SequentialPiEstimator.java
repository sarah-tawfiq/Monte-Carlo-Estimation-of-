import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

/** Baseline single-threaded Monte Carlo estimator. */
public class SequentialPiEstimator implements PiEstimator {

    /** Counting kernel shared with the parallel tasks (identical logic => fair comparison). */
    static long countHits(long samples, Random rnd) {
        long hits = 0;                          // long: safe for N > 2^31
        for (long i = 0; i < samples; i++) {
            double x = rnd.nextDouble();
            double y = rnd.nextDouble();
            if (x * x + y * y <= 1.0) hits++;
        }
        return hits;
    }

    @Override
    public double estimatePi(SimulationConfig config) {
        long n = config.getTotalPoints();
        Random rnd = config.isSeeded() ? new Random(config.getBaseSeed()) : ThreadLocalRandom.current();
        long hits = countHits(n, rnd);
        return 4.0 * hits / n;                  // pi ~ 4 * hits / N
    }

    @Override
    public String getName() { return "Sequential"; }
}
