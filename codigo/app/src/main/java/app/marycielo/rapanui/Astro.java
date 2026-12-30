package app.marycielo.rapanui;

/** Posición del Sol, la Luna y los planetas vistos desde la isla. Error típico bajo medio grado, de sobra para mirar a ojo. */
final class Astro {
  static final double LAT = -27.15, LON = -109.43;
  static final String[] PLANETA = {"Mercurio", "Venus", "Marte", "Júpiter", "Saturno"};
  // Elementos orbitales aproximados del JPL (1800 a 2050): valor en J2000 y cambio por siglo de a, e, I, L, perihelio y nodo.
  private static final double[][] ORB = {
    {0.38709927, 0.00000037, 0.20563593, 0.00001906, 7.00497902, -0.00594749, 252.25032350, 149472.67411175, 77.45779628, 0.16047689, 48.33076593, -0.12534081},
    {0.72333566, 0.00000390, 0.00677672, -0.00004107, 3.39467605, -0.00078890, 181.97909950, 58517.81538729, 131.60246718, 0.00268329, 76.67984255, -0.27769418},
    {1.52371034, 0.00001847, 0.09339410, 0.00007882, 1.84969142, -0.00813131, -4.55343205, 19140.30268499, -23.94362959, 0.44441088, 49.55953891, -0.29257343},
    {5.20288700, -0.00011607, 0.04838624, -0.00013253, 1.30439695, -0.00183714, 34.39644051, 3034.74612775, 14.72847983, 0.21252668, 100.47390909, 0.20469106},
    {9.53667594, -0.00125060, 0.05386179, -0.00050991, 2.48599187, 0.00193609, 49.95424423, 1222.49362201, 92.59887831, -0.41897216, 113.66242448, -0.28867794},
    {1.00000261, 0.00000562, 0.01671123, -0.00004392, -0.00001531, -0.01294668, 100.46457166, 35999.37244981, 102.93768193, 0.32327364, 0, 0}};

  static double sen(double g) { return Math.sin(Math.toRadians(g)); }
  static double cos(double g) { return Math.cos(Math.toRadians(g)); }
  static double siglos(long t) { return (t / 86400000.0 + 2440587.5 - 2451545.0) / 36525; }
  static double vuelta(double g) { g %= 360; return g < 0 ? g + 360 : g; }
  private static double oblicuidad(double T) { return 23.43929 - 0.0130042 * T; }

  private static double[] orbita(int i, double T) {
    double[] o = ORB[i]; double a = o[0] + o[1] * T, e = o[2] + o[3] * T, I = o[4] + o[5] * T, L = o[6] + o[7] * T, p = o[8] + o[9] * T, n = o[10] + o[11] * T, w = p - n;
    double M = Math.toRadians(vuelta(L - p)), E = M; for (int k = 0; k < 8; k++) E -= (E - e * Math.sin(E) - M) / (1 - e * Math.cos(E));
    double x = a * (Math.cos(E) - e), y = a * Math.sqrt(1 - e * e) * Math.sin(E);
    return new double[] {(cos(w) * cos(n) - sen(w) * sen(n) * cos(I)) * x + (-sen(w) * cos(n) - cos(w) * sen(n) * cos(I)) * y,
      (cos(w) * sen(n) + sen(w) * cos(n) * cos(I)) * x + (-sen(w) * sen(n) + cos(w) * cos(n) * cos(I)) * y, sen(w) * sen(I) * x + cos(w) * sen(I) * y};
  }
  /** Longitud y latitud eclípticas de la fecha. */
  private static double[] ecl(double x, double y, double z, double T) { return new double[] {vuelta(Math.toDegrees(Math.atan2(y, x)) + 1.39697 * T), Math.toDegrees(Math.atan2(z, Math.hypot(x, y)))}; }
  static double[] sol(long t) { double T = siglos(t); double[] e = orbita(5, T); return ecl(-e[0], -e[1], -e[2], T); }
  static double[] planeta(int i, long t) { double T = siglos(t); double[] e = orbita(5, T), p = orbita(i, T); return ecl(p[0] - e[0], p[1] - e[1], p[2] - e[2], T); }
  /** Longitud, latitud y distancia en km (términos principales de Meeus). */
  static double[] luna(long t) {
    double T = siglos(t), L = 218.3164477 + 481267.88123421 * T, D = 297.8501921 + 445267.1114034 * T, M = 357.5291092 + 35999.0502909 * T, m = 134.9633964 + 477198.8675055 * T, F = 93.2720950 + 483202.0175233 * T;
    double l = L + 6.288774 * sen(m) + 1.274027 * sen(2 * D - m) + 0.658314 * sen(2 * D) + 0.213618 * sen(2 * m) - 0.185116 * sen(M) - 0.114332 * sen(2 * F) + 0.058793 * sen(2 * D - 2 * m) + 0.057066 * sen(2 * D - M - m)
      + 0.053322 * sen(2 * D + m) + 0.045758 * sen(2 * D - M) - 0.040923 * sen(M - m) - 0.034720 * sen(D) - 0.030383 * sen(M + m) + 0.015327 * sen(2 * D - 2 * F);
    double b = 5.128122 * sen(F) + 0.280602 * sen(m + F) + 0.277693 * sen(m - F) + 0.173237 * sen(2 * D - F) + 0.055413 * sen(2 * D - m + F) + 0.046271 * sen(2 * D - m - F) + 0.032573 * sen(2 * D + F) + 0.017198 * sen(2 * m + F);
    double r = 385000.56 - 20905.355 * cos(m) - 3699.111 * cos(2 * D - m) - 2955.968 * cos(2 * D) - 569.925 * cos(2 * m);
    return new double[] {vuelta(l), b, r};
  }
  /** Ascensión recta y declinación en grados. */
  static double[] ecuatorial(double[] e, long t) {
    double o = oblicuidad(siglos(t)); return new double[] {vuelta(Math.toDegrees(Math.atan2(sen(e[0]) * cos(o) - Math.tan(Math.toRadians(e[1])) * sen(o), cos(e[0])))), Math.toDegrees(Math.asin(sen(e[1]) * cos(o) + cos(e[1]) * sen(o) * sen(e[0])))};
  }
  /** Altura sobre el horizonte y rumbo (0 norte, 90 este). */
  static double[] horizonte(double[] ad, long t) {
    double T = siglos(t), d = T * 36525, h = vuelta(280.46061837 + 360.98564736629 * d) + LON - ad[0];
    return new double[] {Math.toDegrees(Math.asin(sen(LAT) * sen(ad[1]) + cos(LAT) * cos(ad[1]) * cos(h))), vuelta(Math.toDegrees(Math.atan2(sen(h), cos(h) * sen(LAT) - Math.tan(Math.toRadians(ad[1])) * cos(LAT))) + 180)};
  }
  static double[] verSol(long t) { return horizonte(ecuatorial(sol(t), t), t); }
  static double[] verPlaneta(int i, long t) { return horizonte(ecuatorial(planeta(i, t), t), t); }
  /** La Luna está cerca: se corrige por mirarla desde la superficie. */
  static double[] verLuna(long t) { double[] l = luna(t), h = horizonte(ecuatorial(l, t), t); h[0] -= Math.toDegrees(Math.asin(6378.14 / l[2])) * cos(h[0]); return h; }
  static double iluminada(long t) { double[] s = sol(t), l = luna(t); return (1 - cos(l[1]) * cos(l[0] - s[0])) / 2; }
  /** 0 nueva, 90 cuarto creciente, 180 llena, 270 cuarto menguante. */
  static double edad(long t) { return vuelta(luna(t)[0] - sol(t)[0]); }
  static String fase(double edad) {
    String[] n = {"Luna nueva", "Luna creciente", "Cuarto creciente", "Luna gibosa creciente", "Luna llena", "Luna gibosa menguante", "Cuarto menguante", "Luna menguante"};
    double x = vuelta(edad); for (int i = 0; i < 4; i++) if (Math.abs(((x - i * 90 + 540) % 360) - 180) <= 7) return n[i * 2];
    return n[(int) (x / 90) * 2 + 1];
  }
  /** Separación en el cielo entre dos direcciones (altura, rumbo). */
  static double separacion(double[] a, double[] b) { return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, sen(a[0]) * sen(b[0]) + cos(a[0]) * cos(b[0]) * cos(a[1] - b[1]))))); }
}
