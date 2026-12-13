public final class SimulationConfig {

    public static final long NO_SEED = Long.MIN_VALUE;
    private final long totalPoints;
    private final int numTasks;
    private final int numThreads;
    private final long baseSeed;

    public SimulationConfig(long totalPoints, int numTasks, int numThreads, long baseSeed) {

        if (totalPoints <= 0) {
            throw new IllegalArgumentException("totalPoints must be > 0");
        }

        if (numTasks <= 0) {
            throw new IllegalArgumentException("numTasks must be > 0");
        }

        if (numThreads <= 0) {
            throw new IllegalArgumentException("numThreads must be > 0");
        }

        this.totalPoints = totalPoints;
        this.numTasks = numTasks;
        this.numThreads = numThreads;
        this.baseSeed = baseSeed;
    }

    public SimulationConfig(long totalPoints, int numThreads) {

        this(totalPoints, numThreads, numThreads, NO_SEED);
    }

    public static long seedForRun(long baseSeed, int run) {

        return baseSeed == NO_SEED
                ? NO_SEED
                : baseSeed + run * 1_000_003L;
    }

    public boolean isSeeded() {

        return baseSeed != NO_SEED;
    }

    public long getTotalPoints() {

        return totalPoints;
    }

    public int getNumTasks() {

        return numTasks;
    }

    public int getNumThreads() {

        return numThreads;
    }

    public long getBaseSeed() {

        return baseSeed;
    }

}
