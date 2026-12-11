import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ThreadLocalRandom;

public class Main {
    public static void main(String[] args) throws Exception {
        Map<String, String> opt = parse(args);
        int cores = Runtime.getRuntime().availableProcessors();
        int threads = Integer.parseInt(opt.getOrDefault("threads", String.valueOf(cores)));
        int runs = Integer.parseInt(opt.getOrDefault("runs", "5"));
        if (threads < 1) throw new IllegalArgumentException("--threads must be >= 1");
        if (runs < 1) throw new IllegalArgumentException("--runs must be >= 1");
        long seed = opt.containsKey("seed") ? Long.parseLong(opt.get("seed")) : SimulationConfig.NO_SEED;
        if (opt.containsKey("seed") && seed == SimulationConfig.NO_SEED)
            throw new IllegalArgumentException("seed " + seed + " is reserved to mean 'no seed'");

        if (opt.containsKey("scatter")) {
            long n = Long.parseLong(opt.getOrDefault("n", "3000"));
            Path file = Path.of("results", "scatter.csv");
            writeScatterCsv(file, n, seed);
            System.out.println("Saved " + file);
            return;
        }

        if (opt.containsKey("convergence")) {
            Path file = Path.of("results", "convergence.csv");
            ConvergenceExperiment.run(file, threads, runs, seed);
            System.out.println("Saved " + file);
            return;
        }

        if (opt.containsKey("integral")) {
            long n = Long.parseLong(opt.getOrDefault("n", "1000000"));
            if (n < 1) throw new IllegalArgumentException("--n must be >= 1");
            ExpIntegralEstimator.IntegralRow row = new ExpIntegralEstimator().runExperiment(n, threads, runs, seed);
            Path file = Path.of("results", "integral.csv");
            ExpIntegralEstimator.writeCsv(row, file);
            System.out.println("Saved " + file);
            return;
        }

        PiExperimentRunner runner = new PiExperimentRunner(runs, seed);
        if (opt.containsKey("benchmark")) {
            var rows = runner.run(new long[]{100_000, 1_000_000, 10_000_000}, new int[]{1, 2, 4, 8});
            Path file = Path.of("results", "experiments.csv");
            PiExperimentRunner.writeCsv(rows, file);
            System.out.println("Saved " + file);
        } else {
            long n = Long.parseLong(opt.getOrDefault("n", "1000000"));
            if (n < 1) throw new IllegalArgumentException("--n must be >= 1");
            runner.run(new long[]{n}, new int[]{threads});
        }

        writeScatterCsv(Paths.get("results/scatter_test.csv"), 2000, 42);
    }

    private static void writeScatterCsv(Path file, long n, long seed) throws Exception {
        if (n <= 0) {
            throw new IllegalArgumentException("n must be positive");
        }
        Files.createDirectories(file.getParent());
        Random seededRng = (seed != SimulationConfig.NO_SEED) ? new Random(seed) : null;
        try (BufferedWriter writer = Files.newBufferedWriter(file)) {
            writer.write("x,y,inside");
            writer.newLine();
            for (long i = 0; i < n; i++) {
                double x = (seededRng != null) ? seededRng.nextDouble() : ThreadLocalRandom.current().nextDouble();
                double y = (seededRng != null) ? seededRng.nextDouble() : ThreadLocalRandom.current().nextDouble();
                int inside = (x * x + y * y <= 1.0) ? 1 : 0;
                writer.write(x + "," + y + "," + inside);
                writer.newLine();
            }
        }
    }

    private static Map<String, String> parse(String[] args) {
        Map<String, String> map = new HashMap<>();
        for (int i = 0; i < args.length; i++) {
            if (!args[i].startsWith("--")) continue;
            String key = args[i].substring(2);
            boolean hasValue = i + 1 < args.length && !args[i + 1].startsWith("--");
            map.put(key, hasValue ? args[++i] : "true");
        }
        return map;
    }
}

