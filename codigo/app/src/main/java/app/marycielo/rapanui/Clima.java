package app.marycielo.rapanui;

import java.util.HashMap;
import java.util.Map;

/** Un año de oleaje calculado por modelo y sitio (29-dic-2025 a 28-dic-2026, de 8 a 20 h): mínimo, 5%, 10%... 95%, máximo. */
final class Clima {
  static final Map<String, double[]> OLA = crear();
  private static Map<String, double[]> crear() {
    Map<String, double[]> n = new HashMap<>();
    n.put("meteofrance_wave/vinapu", new double[] {0.57, 1.03, 1.17, 1.28, 1.38, 1.46, 1.55, 1.63, 1.7, 1.78, 1.86, 1.92, 2.01, 2.09, 2.19, 2.32, 2.46, 2.65, 2.9, 3.37, 5.54});
    n.put("meteofrance_wave/vaihu", new double[] {0.69, 1.32, 1.49, 1.6, 1.71, 1.81, 1.89, 1.99, 2.08, 2.16, 2.25, 2.34, 2.42, 2.52, 2.63, 2.77, 2.93, 3.16, 3.47, 3.89, 5.75});
    n.put("meteofrance_wave/hangaroa", new double[] {0.38, 1.15, 1.42, 1.64, 1.81, 1.94, 2.06, 2.16, 2.27, 2.37, 2.47, 2.57, 2.71, 2.84, 2.99, 3.19, 3.39, 3.59, 3.82, 4.18, 6.48});
    n.put("meteofrance_wave/anakena", new double[] {0.2, 0.4, 0.45, 0.5, 0.53, 0.58, 0.62, 0.67, 0.72, 0.78, 0.83, 0.89, 0.94, 1, 1.05, 1.13, 1.24, 1.33, 1.47, 1.78, 3.16});
    n.put("ncep_gfswave025/vinapu", new double[] {0.6, 1.22, 1.34, 1.47, 1.55, 1.64, 1.71, 1.77, 1.83, 1.89, 1.95, 2.03, 2.08, 2.15, 2.22, 2.31, 2.43, 2.65, 2.91, 3.35, 5.93});
    n.put("ncep_gfswave025/vaihu", new double[] {0.62, 1.47, 1.66, 1.8, 1.91, 2.01, 2.09, 2.18, 2.28, 2.35, 2.43, 2.5, 2.59, 2.69, 2.78, 2.88, 3.04, 3.23, 3.54, 4.04, 6.08});
    n.put("ncep_gfswave025/hangaroa", new double[] {0.92, 1.69, 1.91, 2.08, 2.25, 2.38, 2.49, 2.58, 2.69, 2.81, 2.91, 3.01, 3.14, 3.24, 3.39, 3.58, 3.76, 3.99, 4.31, 4.69, 6.62});
    n.put("ncep_gfswave025/anakena", new double[] {0.3, 0.71, 0.86, 0.96, 1.03, 1.13, 1.21, 1.28, 1.35, 1.42, 1.49, 1.57, 1.65, 1.74, 1.84, 1.93, 2.05, 2.18, 2.38, 2.75, 4.91});
    n.put("ecmwf_wam/vinapu", new double[] {0.34, 0.8, 0.96, 1.05, 1.15, 1.28, 1.36, 1.46, 1.53, 1.61, 1.67, 1.76, 1.83, 1.9, 2, 2.11, 2.23, 2.44, 2.8, 3.25, 5.41});
    n.put("ecmwf_wam/vaihu", new double[] {0.41, 1.39, 1.67, 1.86, 2.03, 2.12, 2.23, 2.35, 2.43, 2.53, 2.61, 2.72, 2.83, 2.93, 3.05, 3.17, 3.34, 3.52, 3.95, 4.45, 6.47});
    n.put("ecmwf_wam/hangaroa", new double[] {0.39, 1.23, 1.68, 1.9, 2.11, 2.23, 2.34, 2.43, 2.53, 2.61, 2.73, 2.85, 2.96, 3.08, 3.22, 3.41, 3.6, 3.81, 4.02, 4.38, 6.93});
    n.put("ecmwf_wam/anakena", new double[] {0.24, 0.34, 0.39, 0.42, 0.46, 0.51, 0.56, 0.68, 0.86, 1.11, 1.32, 1.51, 1.67, 1.75, 1.85, 1.95, 2.12, 2.26, 2.41, 2.66, 3.84});
    n.put("dwd_gwam/vinapu", new double[] {0.48, 0.91, 1.09, 1.25, 1.4, 1.53, 1.63, 1.69, 1.79, 1.91, 2.04, 2.17, 2.28, 2.41, 2.56, 2.75, 2.96, 3.18, 3.38, 3.77, 6.15});
    n.put("dwd_gwam/vaihu", new double[] {0.48, 1.17, 1.49, 1.7, 1.9, 2.08, 2.21, 2.3, 2.38, 2.48, 2.58, 2.69, 2.82, 2.93, 3.07, 3.2, 3.36, 3.54, 3.95, 4.43, 6.29});
    n.put("dwd_gwam/hangaroa", new double[] {0.42, 0.69, 1.13, 1.69, 2.1, 2.31, 2.51, 2.66, 2.75, 2.85, 2.96, 3.09, 3.24, 3.38, 3.52, 3.67, 3.86, 4.06, 4.31, 4.65, 6.79});
    n.put("dwd_gwam/anakena", new double[] {0.34, 0.57, 0.61, 0.64, 0.68, 0.72, 0.75, 0.78, 0.81, 0.85, 0.89, 0.94, 0.98, 1.05, 1.12, 1.22, 1.34, 1.56, 2.05, 2.76, 4.75});
    return n;
  }
  /** Porcentaje del año con menos ola que esta, en ese sitio y según ese modelo. */
  static double percentil(String modelo, String sitio, double ola) {
    double[] q = OLA.get(modelo + "/" + sitio); if (ola <= q[0]) return 0; if (ola >= q[20]) return 100;
    int i = 0; while (ola >= q[i + 1]) i++;
    return 5 * (i + (ola - q[i]) / (q[i + 1] - q[i]));
  }
}
