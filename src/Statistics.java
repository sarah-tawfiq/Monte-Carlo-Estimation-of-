/** Small statistics helper: mean and sample standard deviation (used to show the variance between runs). */
public final class Statistics {
    private Statistics() {}

    public static double mean(double[] a) {
        double s = 0;
        for (double v : a) s += v;
        return s / a.length;
    }

    /** Sample standard deviation (divides by n-1). */
    public static double stdDev(double[] a) {
        if (a.length < 2) return 0;
        double m = mean(a), s = 0;
        for (double v : a) s += (v - m) * (v - m);
        return Math.sqrt(s / (a.length - 1));
    }
}
