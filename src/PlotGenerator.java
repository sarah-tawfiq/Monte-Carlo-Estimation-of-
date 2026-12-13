import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

public class PlotGenerator {
    static final Color[] C = {
        new Color(31,119,180), new Color(255,127,14), new Color(44,160,44),
        new Color(148,103,189), new Color(140,86,75), new Color(227,119,194)
    };
    static final Path DIR = Path.of("results");

    public static void main(String[] args) throws IOException {
        System.setProperty("java.awt.headless", "true");
        Files.createDirectories(DIR);
        if (Files.exists(DIR.resolve("experiments.csv"))) {
            List<Map<String, Double>> df = csv(DIR.resolve("experiments.csv"));
            plotPi(df); plotErr(df); plotTimes(df); plotSpeedup(df);
        } else System.out.println("Missing results/experiments.csv");
        if (Files.exists(DIR.resolve("convergence.csv"))) plotConv(csv(DIR.resolve("convergence.csv")));
        else System.out.println("Missing results/convergence.csv");
        if (Files.exists(DIR.resolve("scatter_test.csv"))) plotScatter(csv(DIR.resolve("scatter_test.csv")));
        else System.out.println("Missing results/scatter_test.csv");
        if (Files.exists(DIR.resolve("integral.csv"))) plotIntegral(csv(DIR.resolve("integral.csv")));
        else System.out.println("Missing results/integral.csv");
    }

    static List<Map<String, Double>> csv(Path f) throws IOException {
        List<Map<String, Double>> rows = new ArrayList<>();
        List<String> lines = Files.readAllLines(f);
        if (lines.size() < 2) return rows;
        String[] h = lines.get(0).trim().split(",");
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) continue;
            String[] p = lines.get(i).trim().split(",");
            Map<String, Double> r = new HashMap<>();
            for (int c = 0; c < h.length && c < p.length; c++) r.put(h[c], Double.parseDouble(p[c]));
            rows.add(r);
        }
        return rows;
    }

    static TreeMap<Double, List<Map<String, Double>>> group(List<Map<String, Double>> rows, String k) {
        TreeMap<Double, List<Map<String, Double>>> m = new TreeMap<>();
        for (Map<String, Double> r : rows) m.computeIfAbsent(r.get(k), x -> new ArrayList<>()).add(r);
        return m;
    }

    static double[] col(List<Map<String, Double>> rows, String k) {
        return rows.stream().mapToDouble(r -> r.get(k)).toArray();
    }

    static double mean(double[] a) { return Arrays.stream(a).average().orElse(0); }
    static String fmtN(double n) { return String.format(Locale.ROOT, "%,d", (long) n); }
    static double f10(double v) { return Math.pow(10, Math.floor(Math.log10(v))); }
    static double c10(double v) { return Math.pow(10, Math.ceil(Math.log10(v))); }

    static void plotPi(List<Map<String, Double>> df) {
        TreeMap<Double, List<Map<String, Double>>> byT = group(df, "threads");
        double lo = Math.PI, hi = Math.PI, nMin = Double.MAX_VALUE, nMax = 0;
        for (Map<String, Double> r : df) {
            lo = Math.min(lo, r.get("pi_par") - r.get("std_pi"));
            hi = Math.max(hi, r.get("pi_par") + r.get("std_pi"));
            nMin = Math.min(nMin, r.get("n")); nMax = Math.max(nMax, r.get("n"));
        }
        double pad = (hi - lo) * 0.08;
        Plot p = new Plot(900, 650, "Estimated pi vs N", "Number of points N", "Estimated pi", true, false);
        p.range(f10(nMin), c10(nMax), lo - pad, hi + pad); p.axes();
        int idx = 0;
        for (Map.Entry<Double, List<Map<String, Double>>> e : byT.entrySet()) {
            List<Map<String, Double>> g = new ArrayList<>(e.getValue());
            g.sort(Comparator.comparingDouble(r -> r.get("n")));
            Color col = C[idx++ % C.length];
            p.errBars(col(g, "n"), col(g, "pi_par"), col(g, "std_pi"), col);
            p.line(col(g, "n"), col(g, "pi_par"), col, true);
            p.leg(e.getKey().intValue() + " threads", col);
        }
        p.hline(Math.PI, Color.RED); p.leg("Math.PI", Color.RED); p.drawLeg(true); p.save("plot1_pi_vs_n.png");
    }

    static void plotErr(List<Map<String, Double>> df) {
        TreeMap<Double, List<Map<String, Double>>> byN = group(df, "n");
        errPlot("Absolute error vs N", "Number of points N",
            byN.keySet().stream().mapToDouble(Double::doubleValue).toArray(),
            byN.values().stream().mapToDouble(g -> mean(col(g, "abs_error"))).toArray(),
            "mean |error|", 900, 650).save("plot2_error_vs_n.png");
    }

    static void plotTimes(List<Map<String, Double>> df) {
        double tmax = df.stream().mapToDouble(r -> r.get("threads")).max().orElse(1);
        List<Map<String, Double>> g = new ArrayList<>();
        for (Map<String, Double> r : df) if (r.get("threads") == tmax) g.add(r);
        g.sort(Comparator.comparingDouble(r -> r.get("n")));
        double min = Double.MAX_VALUE, max = 0;
        for (Map<String, Double> r : g) {
            min = Math.min(min, Math.min(r.get("seq_ms"), r.get("par_ms")));
            max = Math.max(max, Math.max(r.get("seq_ms"), r.get("par_ms")));
        }
        Plot p = new Plot(900, 650, "Execution time", "Number of points N", "Time (ms)", false, true);
        p.range(-0.6, g.size() - 0.4, f10(min), c10(max));
        String[] cats = new String[g.size()];
        for (int i = 0; i < g.size(); i++) cats[i] = fmtN(g.get(i).get("n"));
        p.cats = cats; p.axes();
        for (int i = 0; i < g.size(); i++) {
            p.bar(i - 0.4, i, g.get(i).get("seq_ms"), C[0]);
            p.bar(i, i + 0.4, g.get(i).get("par_ms"), C[1]);
        }
        p.leg("Sequential", C[0]); p.leg("Parallel (" + (int) tmax + " threads)", C[1]);
        p.drawLeg(true); p.save("plot3_time_seq_vs_par.png");
    }

    static void plotSpeedup(List<Map<String, Double>> df) {
        TreeMap<Double, List<Map<String, Double>>> byN = group(df, "n");
        double tMax = df.stream().mapToDouble(r -> r.get("threads")).max().orElse(1);
        double sMax = Math.max(tMax, df.stream().mapToDouble(r -> r.get("speedup")).max().orElse(1));
        Plot p = new Plot(900, 650, "Speedup vs threads", "Number of threads", "Speedup", false, false);
        p.range(0.5, tMax + 0.5, 0, sMax * 1.08); p.axes();
        int idx = 0;
        for (Map.Entry<Double, List<Map<String, Double>>> e : byN.entrySet()) {
            List<Map<String, Double>> g = new ArrayList<>(e.getValue());
            g.sort(Comparator.comparingDouble(r -> r.get("threads")));
            Color col = C[idx++ % C.length];
            p.line(col(g, "threads"), col(g, "speedup"), col, true);
            p.leg("N=" + fmtN(e.getKey()), col);
        }
        double[] th = group(df, "threads").keySet().stream().mapToDouble(Double::doubleValue).toArray();
        p.line(th, th, Color.BLACK, false); p.leg("Ideal", Color.BLACK); p.drawLeg(false);
        p.save("plot4_speedup_vs_threads.png");
    }

    static void plotConv(List<Map<String, Double>> rows) throws IOException {
        TreeMap<Double, List<Map<String, Double>>> byN = group(rows, "n");
        double lo = Math.PI, hi = Math.PI;
        for (Map<String, Double> r : rows) {
            lo = Math.min(lo, r.get("pi_estimate")); hi = Math.max(hi, r.get("pi_estimate"));
        }
        double pad = (hi - lo) * 0.08;
        Plot a1 = new Plot(700, 550, "Convergence of pi", "N", "Estimated pi", true, false);
        a1.range(f10(byN.firstKey()), c10(byN.lastKey()), lo - pad, hi + pad); a1.axes();
        a1.points(col(rows, "n"), col(rows, "pi_estimate"), C[0]);
        a1.hline(Math.PI, Color.RED); a1.leg("Math.PI", Color.RED); a1.drawLeg(true);
        Plot a2 = errPlot("Error decay", "N",
            byN.keySet().stream().mapToDouble(Double::doubleValue).toArray(),
            byN.values().stream().mapToDouble(g -> mean(col(g, "abs_error"))).toArray(),
            "mean |error|", 700, 550);
        BufferedImage out = new BufferedImage(1400, 550, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = out.createGraphics();
        g.drawImage(a1.img, 0, 0, null); g.drawImage(a2.img, 700, 0, null); g.dispose();
        ImageIO.write(out, "png", new File(DIR.toFile(), "plot5_convergence.png"));
        System.out.println("saved plot5_convergence.png");
    }

    static void plotScatter(List<Map<String, Double>> s) {
        long inside = s.stream().filter(r -> r.get("inside") == 1.0).count();
        double pi = 4.0 * inside / s.size();
        Plot p = new Plot(700, 700, String.format(Locale.ROOT,
            "N = %,d points:  pi ~ %.4f  (|error| = %.4f)", s.size(), pi, Math.abs(pi - Math.PI)),
            "x", "y", false, false);
        p.range(0, 1, 0, 1); p.axes();
        Color in = C[0], out = new Color(214, 39, 40);
        for (Map<String, Double> r : s) p.dot(r.get("x"), r.get("y"), r.get("inside") == 1.0 ? in : out, 3);
        double[] cx = new double[201], cy = new double[201];
        for (int i = 0; i <= 200; i++) {
            double t = Math.PI / 2 * i / 200;
            cx[i] = Math.cos(t); cy[i] = Math.sin(t);
        }
        p.line(cx, cy, Color.BLACK, false);
        p.leg("inside (" + inside + ")", in); p.leg("outside (" + (s.size() - inside) + ")", out);
        p.drawLeg(false); p.save("plot6_scatter.png");
    }

    static void plotIntegral(List<Map<String, Double>> rows) {
        if (rows.isEmpty()) return;
        Map<String, Double> r = rows.get(rows.size() - 1);
        double exact = Math.E - 1.0, seq = r.get("est_seq"), par = r.get("est_par"), err = r.get("abs_error");
        double minV = Math.min(exact, Math.min(seq, par)), maxV = Math.max(exact, Math.max(seq, par));
        double sp = Math.max(maxV - minV, 1e-4);
        Plot p = new Plot(850, 550, String.format(Locale.ROOT,
            "Integral e^x on [0,1] (N=%,d, %d threads, |err|=%.2e)",
            r.get("n").longValue(), r.get("threads").intValue(), err),
            "Estimator / Reference", "Value", false, false);
        p.range(-0.6, 2.4, Math.max(0.0, minV - sp * 2), maxV + sp * 2);
        p.cats = new String[]{"Sequential", "Parallel", "Exact (e - 1)"}; p.axes();
        p.bar(-0.35, 0.35, seq, C[0]); p.bar(0.65, 1.35, par, C[1]); p.bar(1.65, 2.35, exact, C[2]);
        p.hline(exact, Color.RED); p.leg("Exact (e - 1)", Color.RED); p.drawLeg(true);
        p.save("plot7_integral.png");
    }

    static Plot errPlot(String title, String xLab, double[] n, double[] err, String lab, int w, int h) {
        double[] ref = new double[n.length];
        for (int i = 0; i < n.length; i++) ref[i] = err[0] * Math.sqrt(n[0] / n[i]);
        double min = Double.MAX_VALUE, max = 0;
        for (int i = 0; i < n.length; i++) {
            min = Math.min(min, Math.min(err[i], ref[i])); max = Math.max(max, Math.max(err[i], ref[i]));
        }
        Plot p = new Plot(w, h, title, xLab, "Absolute error", true, true);
        p.range(f10(n[0]), c10(n[n.length - 1]), f10(min), c10(max)); p.axes();
        p.line(n, err, C[0], true); p.line(n, ref, Color.BLACK, false);
        p.leg(lab, C[0]); p.leg("1.6422/sqrt(N)", Color.BLACK); p.drawLeg(true);
        return p;
    }

    static class Plot {
        final int w, h, L = 90, R = 30, T = 55, B = 75;
        final BufferedImage img; final Graphics2D g; final boolean xlog, ylog;
        final String xLab, yLab; double xmin, xmax, ymin, ymax; String[] cats;
        final List<Object[]> leg = new ArrayList<>();

        Plot(int w, int h, String title, String xLab, String yLab, boolean xlog, boolean ylog) {
            this.w = w; this.h = h; this.xlog = xlog; this.ylog = ylog; this.xLab = xLab; this.yLab = yLab;
            img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB); g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setColor(Color.WHITE); g.fillRect(0, 0, w, h); g.setColor(Color.BLACK);
            g.setFont(new Font("SansSerif", Font.BOLD, 17)); centered(title, w / 2, 32);
        }

        void range(double x0, double x1, double y0, double y1) { xmin = x0; xmax = x1; ymin = y0; ymax = y1; }
        double tx(double v) { return xlog ? Math.log10(v) : v; }
        double ty(double v) { return ylog ? Math.log10(v) : v; }
        int px(double v) { return L + (int) Math.round((tx(v) - tx(xmin)) / (tx(xmax) - tx(xmin)) * (w - L - R)); }
        int py(double v) { return h - B - (int) Math.round((ty(v) - ty(ymin)) / (ty(ymax) - ty(ymin)) * (h - T - B)); }
        void centered(String s, int cx, int y) { g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, y); }

        void axes() {
            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            List<double[]> xt = new ArrayList<>(), yt = new ArrayList<>();
            List<String> xl = new ArrayList<>(), yl = new ArrayList<>();
            if (cats != null) for (int i = 0; i < cats.length; i++) { xt.add(new double[]{i}); xl.add(cats[i]); }
            else ticks(xmin, xmax, xlog, xt, xl);
            ticks(ymin, ymax, ylog, yt, yl);
            for (int i = 0; i < xt.size(); i++) {
                int x = px(xt.get(i)[0]);
                g.setColor(new Color(225, 225, 225)); g.drawLine(x, T, x, h - B);
                g.setColor(Color.BLACK); g.drawLine(x, h - B, x, h - B + 5); centered(xl.get(i), x, h - B + 20);
            }
            for (int i = 0; i < yt.size(); i++) {
                int y = py(yt.get(i)[0]);
                g.setColor(new Color(225, 225, 225)); g.drawLine(L, y, w - R, y);
                g.setColor(Color.BLACK); g.drawLine(L - 5, y, L, y); g.drawString(yl.get(i), L - 10 - g.getFontMetrics().stringWidth(yl.get(i)), y + 4);
            }
            g.setColor(Color.BLACK); g.drawRect(L, T, w - L - R, h - T - B);
            g.setFont(new Font("SansSerif", Font.PLAIN, 14));
            centered(xLab, L + (w - L - R) / 2, h - 22);
            Graphics2D r = (Graphics2D) g.create(); r.rotate(-Math.PI / 2); r.setFont(g.getFont());
            r.drawString(yLab, -(T + (h - T - B) / 2) - r.getFontMetrics().stringWidth(yLab) / 2, 22); r.dispose();
        }

        static void ticks(double lo, double hi, boolean log, List<double[]> pos, List<String> lab) {
            if (log) {
                for (int e = (int) Math.round(Math.log10(lo)); e <= (int) Math.round(Math.log10(hi)); e++) {
                    pos.add(new double[]{Math.pow(10, e)}); lab.add("1e" + e);
                }
                return;
            }
            double raw = (hi - lo) / 6.0, mag = Math.pow(10, Math.floor(Math.log10(raw))), f = raw / mag;
            double step = (f < 1.5 ? 1 : f < 3 ? 2 : f < 7 ? 5 : 10) * mag;
            int dec = Math.max(0, (int) -Math.floor(Math.log10(step) + 1e-9));
            for (double v = Math.ceil(lo / step - 1e-9) * step; v <= hi + step * 1e-9; v += step) {
                double val = Math.abs(v) < step * 1e-9 ? 0.0 : v;
                pos.add(new double[]{val}); lab.add(String.format(Locale.ROOT, "%." + dec + "f", val));
            }
        }

        void line(double[] x, double[] y, Color col, boolean markers) {
            g.setColor(col); g.setStroke(new BasicStroke(2f));
            for (int i = 1; i < x.length; i++) g.drawLine(px(x[i - 1]), py(y[i - 1]), px(x[i]), py(y[i]));
            g.setStroke(new BasicStroke(1f));
            if (markers) for (int i = 0; i < x.length; i++) g.fillOval(px(x[i]) - 4, py(y[i]) - 4, 8, 8);
        }

        void points(double[] x, double[] y, Color col) {
            g.setColor(new Color(col.getRed(), col.getGreen(), col.getBlue(), 150));
            for (int i = 0; i < x.length; i++) g.fillOval(px(x[i]) - 4, py(y[i]) - 4, 8, 8);
        }

        void dot(double x, double y, Color col, int sz) { g.setColor(col); g.fillOval(px(x) - sz / 2, py(y) - sz / 2, sz, sz); }

        void errBars(double[] x, double[] y, double[] e, Color col) {
            g.setColor(col);
            for (int i = 0; i < x.length; i++) {
                int X = px(x[i]), a = py(y[i] - e[i]), b = py(y[i] + e[i]);
                g.drawLine(X, a, X, b); g.drawLine(X - 4, a, X + 4, a); g.drawLine(X - 4, b, X + 4, b);
            }
        }

        void hline(double y, Color col) {
            g.setColor(col); g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{7, 6}, 0));
            g.drawLine(px(xmin), py(y), px(xmax), py(y)); g.setStroke(new BasicStroke(1f));
        }

        void bar(double x0, double x1, double val, Color col) {
            g.setColor(col); int a = px(x0), b = px(x1), topY = py(val), bot = h - B;
            g.fillRect(a, topY, b - a, bot - topY);
        }

        void leg(String txt, Color col) { leg.add(new Object[]{txt, col}); }

        void drawLeg(boolean topRight) {
            g.setFont(new Font("SansSerif", Font.PLAIN, 12));
            int lw = 0;
            for (Object[] e : leg) lw = Math.max(lw, g.getFontMetrics().stringWidth((String) e[0]));
            int bw = lw + 50, bh = leg.size() * 20 + 10, x = topRight ? w - R - bw - 10 : L + 10, y = T + 10;
            g.setColor(new Color(255, 255, 255, 230)); g.fillRect(x, y, bw, bh);
            g.setColor(Color.LIGHT_GRAY); g.drawRect(x, y, bw, bh);
            int row = y + 18;
            for (Object[] e : leg) {
                g.setColor((Color) e[1]); g.drawLine(x + 8, row - 4, x + 32, row - 4);
                g.setColor(Color.BLACK); g.drawString((String) e[0], x + 38, row); row += 20;
            }
        }

        void save(String name) {
            try { ImageIO.write(img, "png", new File(DIR.toFile(), name)); System.out.println("saved " + name); }
            catch (IOException ex) { throw new UncheckedIOException(ex); }
        }
    }
}