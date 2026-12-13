import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.List;

public class SimulatorGUI extends JFrame {

    private static final Path RESULTS = Path.of("results");

    private final JTextField nField = new JTextField("1000000", 10);
    private final JTextField threadsField = new JTextField(
            String.valueOf(Runtime.getRuntime().availableProcessors()), 10);
    private final JTextField runsField = new JTextField("5", 10);
    private final JTextField seedField = new JTextField("", 10);
    private final JComboBox<String> modeBox = new JComboBox<>(
            new String[]{"Single Run", "Benchmark", "Convergence"});

    private final JTextField intNField = new JTextField("1000000", 10);
    private final JTextField intThreadsField = new JTextField(
            String.valueOf(Runtime.getRuntime().availableProcessors()), 10);
    private final JTextField intRunsField = new JTextField("5", 10);
    private final JTextField intSeedField = new JTextField("", 10);

    private final DefaultTableModel tableModel = new DefaultTableModel();
    private final JTable table = new JTable(tableModel);
    private final JTextArea logArea = new JTextArea();
    private final JLabel statusLabel = new JLabel("Ready");
    private final JProgressBar bar = new JProgressBar();
    private final List<JButton> buttons = new ArrayList<>();

    private volatile boolean busy = false;

    public SimulatorGUI() {
        super("Monte Carlo Simulator (Pi & Integral e^x)");
        setSize(980, 680);
        setMinimumSize(new Dimension(780, 540));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout(8, 8));
        root.setBorder(new EmptyBorder(10, 12, 10, 12));

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Pi Monte Carlo", buildPiTab());
        tabs.addTab("Integral e^x [0,1]", buildIntegralTab());

        table.setRowHeight(22);
        table.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane tableScroll = new JScrollPane(table);
        tableScroll.setBorder(BorderFactory.createTitledBorder("Results"));

        logArea.setEditable(false);
        logArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane logScroll = new JScrollPane(logArea);
        logScroll.setBorder(BorderFactory.createTitledBorder("Console"));

        JSplitPane center = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableScroll, logScroll);
        center.setResizeWeight(0.45);

        JPanel top = new JPanel(new BorderLayout(0, 8));
        JLabel title = new JLabel("Monte Carlo Parallel Simulator");
        title.setFont(new Font("SansSerif", Font.BOLD, 19));
        top.add(title, BorderLayout.NORTH);
        top.add(tabs, BorderLayout.CENTER);

        bar.setStringPainted(true);
        bar.setString("Idle");
        JPanel footer = new JPanel(new BorderLayout(10, 0));
        footer.add(statusLabel, BorderLayout.WEST);
        footer.add(bar, BorderLayout.CENTER);

        root.add(top, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(footer, BorderLayout.SOUTH);
        setContentPane(root);
    }

    private JPanel formGrid() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(new EmptyBorder(8, 8, 8, 8));
        return p;
    }

    private void addRow(JPanel p, GridBagConstraints gbc, int col, int row, String lbl, JComponent c) {
        gbc.gridx = col * 2;
        gbc.gridy = row;
        gbc.weightx = 0.1;
        p.add(new JLabel(lbl), gbc);

        gbc.gridx = col * 2 + 1;
        gbc.weightx = 0.4;
        p.add(c, gbc);
    }

    private JButton btn(String text) {
        JButton b = new JButton(text);
        buttons.add(b);
        return b;
    }

    private JPanel buildPiTab() {
        JPanel p = formGrid();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(p, gbc, 0, 0, "N:", nField);
        addRow(p, gbc, 1, 0, "Threads:", threadsField);
        addRow(p, gbc, 0, 1, "Runs:", runsField);
        addRow(p, gbc, 1, 1, "Seed:", seedField);
        addRow(p, gbc, 0, 2, "Mode:", modeBox);

        JButton runBtn = btn("Run Pi");
        JButton plotBtn = btn("Generate Plots");
        JButton clearBtn = btn("Clear");
        runBtn.addActionListener(e -> runPi());
        plotBtn.addActionListener(e -> runPlots());
        clearBtn.addActionListener(e -> logArea.setText(""));

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.add(runBtn);
        actions.add(plotBtn);
        actions.add(clearBtn);

        gbc.gridx = 2;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        p.add(actions, gbc);
        return p;
    }

    private JPanel buildIntegralTab() {
        JPanel p = formGrid();
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(4, 6, 4, 6);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        addRow(p, gbc, 0, 0, "N:", intNField);
        addRow(p, gbc, 1, 0, "Threads:", intThreadsField);
        addRow(p, gbc, 0, 1, "Runs:", intRunsField);
        addRow(p, gbc, 1, 1, "Seed:", intSeedField);

        JLabel exactLbl = new JLabel(String.format(
                Locale.ROOT, "Exact e - 1 = %.6f (saves results/integral.csv)",
                ExpIntegralEstimator.EXACT_VALUE));
        JButton runIntBtn = btn("Run Integral");
        runIntBtn.addActionListener(e -> runIntegral());

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        p.add(exactLbl, gbc);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        right.add(runIntBtn);
        gbc.gridx = 2;
        gbc.gridwidth = 2;
        p.add(right, gbc);
        return p;
    }

    private List<String> buildCommonArgs(JTextField nF, JTextField tF, JTextField rF, JTextField sF) {
        long n = Long.parseLong(nF.getText().trim());
        int t = Integer.parseInt(tF.getText().trim());
        int r = Integer.parseInt(rF.getText().trim());
        if (n < 1 || t < 1 || r < 1) {
            throw new IllegalArgumentException("N, Threads, and Runs must be >= 1.");
        }
        List<String> args = new ArrayList<>(List.of(
                "--n", String.valueOf(n),
                "--threads", String.valueOf(t),
                "--runs", String.valueOf(r)));
        String seed = sF.getText().trim();
        if (!seed.isEmpty()) {
            Long.parseLong(seed);
            args.add("--seed");
            args.add(seed);
        }
        return args;
    }

    private void runPi() {
        String mode = (String) modeBox.getSelectedItem();
        List<String> args;
        try {
            args = buildCommonArgs(nField, threadsField, runsField, seedField);
        } catch (Exception ex) {
            error(ex.getMessage());
            return;
        }
        if ("Benchmark".equals(mode)) args.add("--benchmark");
        else if ("Convergence".equals(mode)) args.add("--convergence");

        launch("Pi (" + mode + ")", args, false, () -> {
            if ("Benchmark".equals(mode)) loadCsv(RESULTS.resolve("experiments.csv"));
            else if ("Convergence".equals(mode)) loadCsv(RESULTS.resolve("convergence.csv"));
            else loadSinglePiRows();
        });
    }

    private void runIntegral() {
        List<String> args;
        try {
            args = buildCommonArgs(intNField, intThreadsField, intRunsField, intSeedField);
        } catch (Exception ex) {
            error(ex.getMessage());
            return;
        }
        args.add("--integral");
        launch("Integral e^x", args, false, () -> loadCsv(RESULTS.resolve("integral.csv")));
    }

    private void runPlots() {
        launch("PlotGenerator", List.of(), true, () ->
                log("Saved plots in " + RESULTS.toAbsolutePath() + "\n"));
    }

    private void launch(String title, List<String> args, boolean isPlots, Runnable after) {
        if (busy) return;
        busy = true;
        buttons.forEach(b -> b.setEnabled(false));
        statusLabel.setText("Running: " + title);
        bar.setIndeterminate(true);
        bar.setString("Running...");
        log("\n=== " + title + " ===\n");

        Thread worker = new Thread(() -> {
            PrintStream oldOut = System.out, oldErr = System.err;
            try {
                OutputStream out = new OutputStream() {
                    private final ByteArrayOutputStream buf = new ByteArrayOutputStream();
                    @Override public synchronized void write(int b) {
                        buf.write(b);
                        if (b == '\n') flush();
                    }
                    @Override public synchronized void flush() {
                        if (buf.size() > 0) {
                            log(buf.toString(StandardCharsets.UTF_8));
                            buf.reset();
                        }
                    }
                };
                PrintStream ps = new PrintStream(out, true, StandardCharsets.UTF_8);
                System.setOut(ps);
                System.setErr(ps);

                if (isPlots) PlotGenerator.main(new String[0]);
                else Main.main(args.toArray(new String[0]));
                ps.flush();

                SwingUtilities.invokeLater(() -> {
                    after.run();
                    statusLabel.setText("Done: " + title);
                    bar.setIndeterminate(false);
                    bar.setValue(100);
                    bar.setString("Done");
                });
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    log("ERROR: " + ex.getMessage() + "\n");
                    statusLabel.setText("Failed");
                    bar.setString("Failed");
                    error(ex.toString());
                });
            } finally {
                System.setOut(oldOut);
                System.setErr(oldErr);
                SwingUtilities.invokeLater(() -> {
                    busy = false;
                    buttons.forEach(b -> b.setEnabled(true));
                    bar.setIndeterminate(false);
                });
            }
        });
        worker.setDaemon(true);
        worker.start();
    }

    private void loadCsv(Path csv) {
        try {
            if (!Files.exists(csv)) {
                log("Missing file: " + csv + "\n");
                return;
            }
            List<String> lines = Files.readAllLines(csv);
            if (lines.isEmpty()) return;
            String[] cols = lines.get(0).trim().split(",");
            tableModel.setDataVector(new Object[0][cols.length], cols);
            for (int i = 1; i < lines.size(); i++) {
                if (!lines.get(i).isBlank()) {
                    tableModel.addRow(lines.get(i).trim().split(",", -1));
                }
            }
        } catch (IOException ex) {
            log("Read error: " + ex.getMessage() + "\n");
        }
    }

    private void loadSinglePiRows() {
        String[] cols = {"N", "Threads", "Seq(ms)", "Par(ms)", "Speedup",
                "Efficiency", "Pi(seq)", "Pi(par)", "Std", "Abs Error"};
        tableModel.setDataVector(new Object[0][cols.length], cols);
        for (String line : logArea.getText().split("\\R")) {
            String t = line.trim();
            if (t.matches("[0-9][0-9,]*(\\s+.*)?")) {
                String[] parts = t.split("\\s+");
                if (parts.length == 10) tableModel.addRow(parts);
            }
        }
    }

    private void log(String s) {
        SwingUtilities.invokeLater(() -> {
            logArea.append(s);
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }

    private void error(String msg) {
        JOptionPane.showMessageDialog(this, msg, "Error", JOptionPane.ERROR_MESSAGE);
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) { }
            new SimulatorGUI().setVisible(true);
        });
    }
}