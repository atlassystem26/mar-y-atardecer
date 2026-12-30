package app.marycielo.rapanui;

/** Lo mínimo para dibujar el widget. En el teléfono lo hace Android; en las pruebas, Java, para poder verlo. Medidas en dp, colores ARGB. */
interface Lienzo {
  void fondo(float w, float h, float radio, int arriba, int abajo);
  void caja(float x, float y, float w, float h, float radio, int color);
  void circulo(float x, float y, float r, int color);
  /** Puntos x,y seguidos. ancho 0 rellena. */
  void trazo(float[] p, boolean cerrado, float ancho, int color);
  /** alinea: 0 izquierda, 1 centro, 2 derecha. y es la línea base. fuente: 0 normal, 1 negrita, 2 título. */
  void texto(String s, float x, float y, float tam, int fuente, int color, int alinea);
  float ancho(String s, float tam, int fuente);
}
