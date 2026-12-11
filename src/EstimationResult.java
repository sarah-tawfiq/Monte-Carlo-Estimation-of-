/** Result of one measured run. Created only by PiExperimentRunner. */
public final class EstimationResult {
    private final double piEstimate;
    private final double absError;
    private final long timeNanos;
    private final long samples;
    private final int threads;

    public EstimationResult(double piEstimate, long timeNanos, long samples, int threads) {
        this.piEstimate = piEstimate;
        this.absError = Math.abs(piEstimate - Math.PI);
        this.timeNanos = timeNanos;
        this.samples = samples;
        this.threads = threads;
    }

    public double getPiEstimate() { return piEstimate; }
    public double getAbsError() { return absError; }
    public long getTimeNanos() { return timeNanos; }
    public double getTimeMillis() { return timeNanos / 1_000_000.0; }
    public long getSamples() { return samples; }
    public int getThreads() { return threads; }
}
