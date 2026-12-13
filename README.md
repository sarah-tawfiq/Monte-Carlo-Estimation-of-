# MonteCarloPi

A Monte Carlo estimator for pi written in pure Java (no external libraries). The project compares a sequential implementation against a multi-threaded one in terms of accuracy, running time and speedup, using `Math.PI` as the reference value.

As an extra, the same sampling approach is used to estimate the integral of e^x over [0, 1] and the result is checked against the exact value, e - 1.

The program can be run from the command line, and there is also a small Swing GUI (`SimulatorGUI`) for running the simulation interactively.

## How it works

Random points (x, y) are drawn uniformly from the unit square. A point counts as "inside" if x^2 + y^2 <= 1, i.e. it falls in the quarter of the unit circle. The ratio of inside points to total points approximates pi/4, so:

    pi ~ 4 * (points inside) / N

The parallel version splits the N samples across several threads, each one counting its own hits, and the counts are combined at the end.

The integral of e^x on [0, 1] is estimated by averaging e^x over N random values of x in [0, 1].

## Project structure

```
MonteCarloPi/
├── src/
│   ├── Main.java
│   ├── SimulationConfig.java
│   ├── EstimationResult.java
│   ├── PiEstimator.java
│   ├── SequentialPiEstimator.java
│   ├── ParallelPiEstimator.java
│   ├── PiExperimentRunner.java
│   ├── ConvergenceExperiment.java
│   ├── ExpIntegralEstimator.java
│   ├── Statistics.java
│   ├── PlotGenerator.java
│   └── SimulatorGUI.java
├── results/
│   └── .gitkeep
└── out/              (created by the compile step)
```

| File | Purpose |
|------|---------|
| `Main.java` | Entry point. Parses the command-line flags and runs the selected experiments. |
| `SimulationConfig.java` | Simulation settings: values of N, thread counts, seeds and other constants. |
| `EstimationResult.java` | Holds the outcome of one estimation (estimate, error, elapsed time). |
| `PiEstimator.java` | Common interface for the pi estimators. |
| `SequentialPiEstimator.java` | Single-threaded estimator. |
| `ParallelPiEstimator.java` | Multi-threaded estimator. |
| `PiExperimentRunner.java` | Runs the benchmarks and computes mean, standard deviation and speedup. |
| `ConvergenceExperiment.java` | Increases N step by step and records how the error shrinks. |
| `ExpIntegralEstimator.java` | Sequential and parallel estimation of the integral of e^x on [0, 1]. |
| `Statistics.java` | Helpers for mean, standard deviation and absolute error. |
| `PlotGenerator.java` | Reads the CSV files in `results/` and draws the 7 PNG plots with `Graphics2D` and `ImageIO`. |
| `SimulatorGUI.java` | Interactive graphical front end. |

`out/` only contains compiled classes and can be deleted and regenerated at any time. `results/` holds a `.gitkeep` so the folder exists in a clean checkout; the generated CSV and PNG files are written there.

## Requirements

- A JDK with `javac` and `java` available on the `PATH`
- `java.awt` and `javax.imageio` (included in standard JDK distributions)

No build tool or third-party dependency is needed.

## Build and run

Run all commands from the `MonteCarloPi` folder (the one that contains `src/` and `results/`). The commands below are for PowerShell.

**1. Compile**

```powershell
mkdir out -Force
javac -d out (Get-ChildItem -Path src -Recurse -Filter *.java).FullName
```

**2. Run the experiments**

```powershell
java -cp out Main --benchmark --convergence --scatter --integral
```

Supported flags:

| Flag | Experiment |
|------|------------|
| `--benchmark` | Sequential vs. parallel runs over several values of N and thread counts |
| `--convergence` | Error of the pi estimate as N grows |
| `--scatter` | Sample of random points, used for the scatter plot |
| `--integral` | Estimation of the integral of e^x on [0, 1] |

Flags can be combined as shown above or used one at a time. Each experiment writes its CSV file to `results/`.

**3. Generate the plots**

```powershell
java -cp out PlotGenerator
```

This reads the CSV files and writes the seven PNG files to `results/`. It runs in headless mode (`java.awt.headless=true`), so no window is opened.

**4. Launch the GUI (optional)**

```powershell
java -cp out SimulatorGUI
```

## Output files

All output goes to `results/`.

### CSV data

| File | Content |
|------|---------|
| `experiments.csv` | Sequential vs. parallel results per N and thread count: `seq_ms`, `par_ms`, `speedup`, `pi_par`, `std_pi`, `abs_error` |
| `convergence.csv` | `pi_estimate` and `abs_error` for increasing N |
| `scatter.csv` | Sample points: `x`, `y` and `inside` (whether the point lies within the quarter circle) |
| `integral.csv` | Integral estimates `est_seq` and `est_par`, with `abs_error` against e - 1 |

### Plots

| File | Shows |
|------|-------|
| `plot1_pi_vs_n.png` | Estimated pi with error bars for each N and thread count, against `Math.PI` |
| `plot2_error_vs_n.png` | Mean absolute error as N grows, against the 1/sqrt(N) reference curve |
| `plot3_time_seq_vs_par.png` | Running time in ms, sequential vs. parallel, across N |
| `plot4_speedup_vs_threads.png` | Speedup as the thread count increases, against ideal speedup |
| `plot5_convergence.png` | Combined view of the pi estimate converging and the error decreasing |
| `plot6_scatter.png` | Random points inside and outside the quarter circle, with the estimate and its error |
| `plot7_integral.png` | Sequential and parallel integral estimates against the exact value e - 1 |

## Notes

- The statistical error of a Monte Carlo estimate falls roughly as 1/sqrt(N), so getting one more correct digit takes about 100 times more samples.
- The parallel version only pays off for large N. For small N the cost of creating and joining threads is larger than the sampling work itself, and the speedup can be below 1.
- Speedup is expected to stay under the ideal linear curve, since thread management and the number of physical cores both limit it.