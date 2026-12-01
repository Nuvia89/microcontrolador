package simulador.ui.circuito;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;

/**
 * Dibuja el circuito (componentes, cables, terminales y etiquetas) sobre un
 * {@link GraphicsContext} de JavaFX. Clase puramente de vista: no modifica el
 * modelo y no contiene lógica de la CPU.
 *
 * <p>Colores de los cables según el nivel lógico de la red:</p>
 * <ul>
 *   <li>ALTO → rojo {@code #E05B5B};</li>
 *   <li>BAJO → azul/gris {@code #5B7FE0};</li>
 *   <li>flotante → gris {@code #8A8A8A}.</li>
 * </ul>
 */
public final class DibujanteCircuito {

    /** Fondo del lienzo (misma familia oscura del tema). */
    public static final Color FONDO = Color.web("#1B1B1D");
    /** Rejilla suave. */
    public static final Color REJILLA = Color.web("#2A2A2C");
    /** Contorno de componentes. */
    public static final Color CONTORNO = Color.web("#C8C8CC");
    /** Texto de etiquetas. */
    public static final Color TEXTO = Color.web("#FFFFFF");
    /** Texto tenue. */
    public static final Color TEXTO_TENUE = Color.web("#B0B0B0");
    /** Cable sin nivel (flotante). */
    public static final Color CABLE_FLOTANTE = Color.web("#8A8A8A");
    /** Cable en nivel alto. */
    public static final Color CABLE_ALTO = Color.web("#E05B5B");
    /** Cable en nivel bajo. */
    public static final Color CABLE_BAJO = Color.web("#5B7FE0");
    /** Terminal libre (sin cablear). */
    public static final Color TERMINAL_LIBRE = Color.web("#7A7A7E");
    /** Terminal cableado. */
    public static final Color TERMINAL_CABLEADO = Color.web("#D7D7DA");
    /** Selección. */
    public static final Color SELECCION = Color.web("#4EC9B0");
    /** Cable en edición (previsualización). */
    public static final Color PREVISUALIZACION = Color.web("#E5C07B");

    /** Radio de un terminal. */
    public static final double RADIO_TERMINAL = 4.5;

    private final Circuito circuito;

    public DibujanteCircuito(Circuito circuito) {
        this.circuito = circuito;
    }

    /** Dibuja el circuito completo (fondo, rejilla, cables, componentes). */
    public void dibujar(GraphicsContext g, double ancho, double alto,
                        Terminal origenCable, double px, double py) {
        g.setFill(FONDO);
        g.fillRect(0, 0, ancho, alto);
        dibujarRejilla(g, ancho, alto);

        // Cables debajo de los componentes
        for (Cable cb : circuito.getCables()) {
            dibujarCable(g, cb);
        }
        // Previsualización del cable que se está trazando
        if (origenCable != null) {
            g.setStroke(PREVISUALIZACION);
            g.setLineWidth(2.5);
            g.strokeLine(origenCable.getX(), origenCable.getY(), px, py);
        }
        // Componentes encima
        for (Componente c : circuito.getComponentes()) {
            dibujarComponente(g, c);
        }
    }

    private void dibujarRejilla(GraphicsContext g, double ancho, double alto) {
        g.setStroke(REJILLA);
        g.setLineWidth(1);
        double paso = 20;
        for (double x = 0; x <= ancho; x += paso) {
            g.strokeLine(x, 0, x, alto);
        }
        for (double y = 0; y <= alto; y += paso) {
            g.strokeLine(0, y, ancho, y);
        }
    }

    // ------------------------------- Cables --------------------------------

    private void dibujarCable(GraphicsContext g, Cable cb) {
        g.setStroke(colorDeNivel(cb.getA().getNivel(), cb.getB().getNivel()));
        g.setLineWidth(cb.isSeleccionado() ? 4 : 2.5);
        g.strokeLine(cb.getA().getX(), cb.getA().getY(), cb.getB().getX(), cb.getB().getY());
    }

    private Color colorDeNivel(int a, int b) {
        int nivel = a != ResolvedorCircuito.FLOTANTE ? a : b;
        return switch (nivel) {
            case ResolvedorCircuito.ALTO -> CABLE_ALTO;
            case ResolvedorCircuito.BAJO -> CABLE_BAJO;
            default -> CABLE_FLOTANTE;
        };
    }

    // ----------------------------- Componentes ------------------------------

    private void dibujarComponente(GraphicsContext g, Componente c) {
        double x = c.getX();
        double y = c.getY();
        double w = c.getAncho();
        double h = c.getAlto();

        switch (c.getTipo()) {
            case MICRO -> dibujarMicro(g, c, x, y, w, h);
            case LED -> dibujarLed(g, c, x, y, w, h);
            case BOTON -> dibujarBoton(g, c, x, y, w, h);
            case INTERRUPTOR -> dibujarInterruptor(g, c, x, y, w, h);
            case POTENCIOMETRO -> dibujarPot(g, c, x, y, w, h);
            case RESISTENCIA -> dibujarResistencia(g, c, x, y, w, h);
            case DISPLAY -> dibujarDisplay(g, c, x, y, w, h);
            case VCC -> dibujarVcc(g, c, x, y, w, h);
            case GND -> dibujarGnd(g, c, x, y, w, h);
        }

        // Selección
        if (c.isSeleccionado()) {
            g.setStroke(SELECCION);
            g.setLineWidth(2);
            g.strokeRect(x - 4, y - 4, w + 8, h + 8);
        }
        // Terminales encima de todo
        for (Terminal t : c.getTerminales()) {
            boolean cableado = hayCableEn(t);
            g.setFill(cableado ? TERMINAL_CABLEADO : TERMINAL_LIBRE);
            g.fillOval(t.getX() - RADIO_TERMINAL, t.getY() - RADIO_TERMINAL,
                    RADIO_TERMINAL * 2, RADIO_TERMINAL * 2);
            g.setStroke(Color.web("#101010"));
            g.setLineWidth(1);
            g.strokeOval(t.getX() - RADIO_TERMINAL, t.getY() - RADIO_TERMINAL,
                    RADIO_TERMINAL * 2, RADIO_TERMINAL * 2);
        }
        // Etiquetas del componente
        dibujarEtiquetas(g, c, x, y, w, h);
    }

    private boolean hayCableEn(Terminal t) {
        for (Cable cb : circuito.getCables()) {
            if (cb.getA() == t || cb.getB() == t) {
                return true;
            }
        }
        return false;
    }

    private void dibujarMicro(GraphicsContext g, Componente c,
                              double x, double y, double w, double h) {
        g.setFill(Color.web("#101012"));
        g.fillRoundRect(x, y, w, h, 8, 8);
        g.setStroke(CONTORNO);
        g.setLineWidth(2);
        g.strokeRoundRect(x, y, w, h, 8, 8);
        // muesca del pin 1
        g.setFill(Color.web("#3C3C3C"));
        g.fillOval(x + w / 2 - 8, y + 6, 16, 16);

        g.setFill(TEXTO);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 14));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("ATmega328P", x + w / 2, y + h / 2 - 6);
        g.setFill(TEXTO_TENUE);
        g.setFont(Font.font("Segoe UI", 11));
        g.fillText("Arduino Uno", x + w / 2, y + h / 2 + 10);

        // nombres de los pines junto a cada terminal
        g.setFont(Font.font("Consolas", FontWeight.NORMAL, 10));
        for (Terminal t : c.getTerminales()) {
            g.setFill(TEXTO_TENUE);
            if (t.getX() < x + w / 2) {
                g.setTextAlign(TextAlignment.RIGHT);
                g.fillText(t.getNombre(), t.getX() - 7, t.getY() + 3.5);
            } else {
                g.setTextAlign(TextAlignment.LEFT);
                g.fillText(t.getNombre(), t.getX() + 7, t.getY() + 3.5);
            }
        }
        g.setTextAlign(TextAlignment.CENTER);
    }

    private void dibujarLed(GraphicsContext g, Componente c,
                            double x, double y, double w, double h) {
        double cx = x + w / 2;
        double cy = y + h / 2 - 4;
        double r = Math.min(w, h) / 2 - 6;
        String bombilla = c.getColor();          // rojo por defecto
        // bombilla
        if (c.isEncendido()) {
            g.setFill(Color.web(bombilla));
            g.fillOval(cx - r, cy - r, r * 2, r * 2);
            g.setFill(Color.web(iluminar(bombilla), 0.6));
            g.fillOval(cx - r / 2, cy - r / 2, r, r);
        } else {
            g.setFill(Color.web(apagar(bombilla)));
            g.fillOval(cx - r, cy - r, r * 2, r * 2);
        }
        g.setStroke(CONTORNO);
        g.setLineWidth(1.5);
        g.strokeOval(cx - r, cy - r, r * 2, r * 2);
        // patitas hacia los terminales
        g.setStroke(CONTORNO);
        g.setLineWidth(2);
        g.strokeLine(x + 6, cy, c.terminal("A") != null ? c.terminal("A").getX() : x, cy);
        g.strokeLine(x + w - 6, cy, c.terminal("K") != null ? c.terminal("K").getX() : x + w, cy);
    }

    /** Color del LED apagado: la misma bombilla mezclada al 35 % con negro. */
    private static String apagar(String hex) {
        return mezclar(hex, 0.35, 0);
    }

    /** Brillo de la bombilla encendida: la misma mezclada al 40 % con blanco. */
    private static String iluminar(String hex) {
        return mezclar(hex, 0.40, 255);
    }

    /**
     * Mezcla un color hexadecimal: {@code canal * factor + fondo * (1 - factor)},
     * donde {@code fondo} es 0 (negro) o 255 (blanco).
     */
    private static String mezclar(String hex, double factor, int fondo) {
        String t = hex.startsWith("#") ? hex.substring(1) : hex;
        int r = (int) Integer.parseInt(t.substring(0, 2), 16);
        int g = (int) Integer.parseInt(t.substring(2, 4), 16);
        int b = (int) Integer.parseInt(t.substring(4, 6), 16);
        r = (int) Math.round(r * factor + fondo * (1 - factor));
        g = (int) Math.round(g * factor + fondo * (1 - factor));
        b = (int) Math.round(b * factor + fondo * (1 - factor));
        return String.format("#%02X%02X%02X",
                Math.min(255, Math.max(0, r)),
                Math.min(255, Math.max(0, g)),
                Math.min(255, Math.max(0, b)));
    }

    private void dibujarBoton(GraphicsContext g, Componente c,
                              double x, double y, double w, double h) {
        double cx = x + w / 2;
        double cy = y + h / 2 - 6;
        // base
        g.setFill(Color.web("#2F2F33"));
        g.fillRoundRect(x + 8, cy, w - 16, h - 16, 4, 4);
        g.setStroke(CONTORNO);
        g.setLineWidth(1.5);
        g.strokeRoundRect(x + 8, cy, w - 16, h - 16, 4, 4);
        // botón (más abajo si está pulsado)
        double desplazamiento = c.isPulsado() ? 4 : 0;
        g.setFill(c.isPulsado() ? Color.web("#4EC9B0") : Color.web("#8A8A8E"));
        g.fillOval(cx - 12, cy - 10 + desplazamiento, 24, 20);
        // conectores
        g.setStroke(CONTORNO);
        g.setLineWidth(2);
        Terminal t1 = c.getTerminales().size() > 0 ? c.getTerminales().get(0) : null;
        Terminal t2 = c.getTerminales().size() > 1 ? c.getTerminales().get(1) : null;
        if (t1 != null) {
            g.strokeLine(x + 4, y + h - 8, t1.getX(), t1.getY());
        }
        if (t2 != null) {
            g.strokeLine(x + w - 4, y + h - 8, t2.getX(), t2.getY());
        }
    }

    private void dibujarInterruptor(GraphicsContext g, Componente c,
                                    double x, double y, double w, double h) {
        double cy = y + h / 2 - 6;
        g.setStroke(CONTORNO);
        g.setLineWidth(2);
        Terminal t1 = c.getTerminales().get(0);
        Terminal t2 = c.getTerminales().get(1);
        g.strokeLine(t1.getX(), cy, t2.getX(), cy);
        // palanca
        if (c.isCerrado()) {
            g.setStroke(SELECCION);
            g.strokeLine(t1.getX(), cy, t2.getX(), cy);
        } else {
            g.setStroke(CONTORNO);
            g.strokeLine(t1.getX(), cy, (t1.getX() + t2.getX()) / 2, cy - 14);
            g.strokeLine((t1.getX() + t2.getX()) / 2, cy - 14, t2.getX(), cy - 2);
        }
        g.setFill(Color.web("#2F2F33"));
        g.fillOval(t1.getX() - 3, cy - 3, 6, 6);
        g.fillOval(t2.getX() - 3, cy - 3, 6, 6);
    }

    private void dibujarPot(GraphicsContext g, Componente c,
                            double x, double y, double w, double h) {
        g.setFill(Color.web("#2F2F33"));
        g.fillRoundRect(x + 6, y + 6, w - 12, h - 18, 6, 6);
        g.setStroke(CONTORNO);
        g.setLineWidth(1.5);
        g.strokeRoundRect(x + 6, y + 6, w - 12, h - 18, 6, 6);
        // cursor (línea + pestaña según valor)
        double yCursor = y + 14 + (h - 36) * (1 - c.getValor());
        g.setStroke(SELECCION);
        g.setLineWidth(3);
        g.strokeLine(x + 12, yCursor, x + w - 12, yCursor);
        g.setFill(SELECCION);
        g.fillOval(x + w - 16, yCursor - 5, 10, 10);
        g.setFill(TEXTO_TENUE);
        g.setFont(Font.font("Consolas", 10));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText((int) Math.round(c.getValor() * 100) + "%", x + w / 2, y + h - 6);
    }

    private void dibujarResistencia(GraphicsContext g, Componente c,
                                    double x, double y, double w, double h) {
        double cy = y + h / 2;
        g.setStroke(CONTORNO);
        g.setLineWidth(2);
        g.strokeLine(x, cy, x + 10, cy);
        g.strokeLine(x + w - 10, cy, x + w, cy);
        g.setFill(Color.web("#3A3A3E"));
        g.fillRoundRect(x + 10, cy - 7, w - 20, 14, 3, 3);
        g.setStroke(CONTORNO);
        g.setLineWidth(1);
        g.strokeRoundRect(x + 10, cy - 7, w - 20, 14, 3, 3);
        // bandas de color
        String[] bandas = {"#8A5A2B", "#000000", "#FF0000"};
        for (int i = 0; i < bandas.length; i++) {
            g.setFill(Color.web(bandas[i]));
            g.fillRect(x + 16 + i * 8, cy - 7, 3, 14);
        }
    }

    private void dibujarDisplay(GraphicsContext g, Componente c,
                                double x, double y, double w, double h) {
        g.setFill(Color.web("#101012"));
        g.fillRoundRect(x, y, w, h - 16, 6, 6);
        g.setStroke(CONTORNO);
        g.setLineWidth(1.5);
        g.strokeRoundRect(x, y, w, h - 16, 6, 6);

        // segmento dígito (siete segmentos básicos)
        int digito = c.getDigito();
        double sx = x + w / 2;
        double sy = y + (h - 16) / 2;
        double largo = 14;
        double grueso = 4;
        boolean[][] segs = segmentos(digito);
        g.setFill(Color.web("#FF5B5B"));
        // a: arriba, b: sup-der, c: inf-der, d: abajo, e: inf-izq, f: sup-izq, g: medio
        if (segs[0][0]) g.fillRect(sx - largo, sy - 22, largo * 2, grueso);
        if (segs[0][1]) g.fillRect(sx + largo - grueso, sy - 22, grueso, 22);
        if (segs[0][2]) g.fillRect(sx + largo - grueso, sy + 2, grueso, 22);
        if (segs[0][3]) g.fillRect(sx - largo, sy + 20, largo * 2, grueso);
        if (segs[0][4]) g.fillRect(sx - largo, sy + 2, grueso, 22);
        if (segs[0][5]) g.fillRect(sx - largo, sy - 22, grueso, 22);
        if (segs[0][6]) g.fillRect(sx - largo, sy - grueso / 2, largo * 2, grueso);

        g.setFill(TEXTO_TENUE);
        g.setFont(Font.font("Consolas", 10));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("D3 D2 D1 D0", x + w / 2, y + h - 4);
    }

    /** Matriz [1][7] con los segmentos a..g encendidos para un dígito 0–15. */
    private boolean[][] segmentos(int digito) {
        boolean[][] on = new boolean[1][7];
        if (digito < 0 || digito > 15) {
            return on;
        }
        //                 a     b     c     d     e     f     g
        final int[][] tabla = {
                {1, 1, 1, 1, 1, 1, 0}, // 0
                {0, 1, 1, 0, 0, 0, 0}, // 1
                {1, 1, 0, 1, 1, 0, 1}, // 2
                {1, 1, 1, 1, 0, 0, 1}, // 3
                {0, 1, 1, 0, 0, 1, 1}, // 4
                {1, 0, 1, 1, 0, 1, 1}, // 5
                {1, 0, 1, 1, 1, 1, 1}, // 6
                {1, 1, 1, 0, 0, 0, 0}, // 7
                {1, 1, 1, 1, 1, 1, 1}, // 8
                {1, 1, 1, 1, 0, 1, 1}, // 9
                {1, 1, 1, 0, 1, 1, 1}, // A
                {0, 0, 1, 1, 1, 1, 1}, // b
                {1, 0, 0, 1, 1, 1, 0}, // C
                {0, 1, 1, 1, 1, 0, 1}, // d
                {1, 0, 0, 1, 1, 1, 1}, // E
                {1, 0, 0, 0, 1, 1, 1}  // F
        };
        for (int i = 0; i < 7; i++) {
            on[0][i] = tabla[digito][i] == 1;
        }
        return on;
    }

    private void dibujarVcc(GraphicsContext g, Componente c,
                            double x, double y, double w, double h) {
        double cx = x + w / 2;
        g.setStroke(CABLE_ALTO);
        g.setLineWidth(2.5);
        g.strokeLine(cx, y + 8, cx, y + h);
        g.strokeLine(cx - 8, y + 8, cx + 8, y + 8);
        g.strokeLine(cx - 5, y + 14, cx + 5, y + 14);
        g.setFill(CABLE_ALTO);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("5 V", cx, y + 4);
    }

    private void dibujarGnd(GraphicsContext g, Componente c,
                            double x, double y, double w, double h) {
        double cx = x + w / 2;
        g.setStroke(CABLE_BAJO);
        g.setLineWidth(2.5);
        g.strokeLine(cx, y, cx, y + 8);
        g.strokeLine(cx - 10, y + 8, cx + 10, y + 8);
        g.strokeLine(cx - 6, y + 14, cx + 6, y + 14);
        g.strokeLine(cx - 3, y + 20, cx + 3, y + 20);
        g.setFill(CABLE_BAJO);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText("GND", cx, y + h + 12);
    }

    /** Etiqueta: nombre + pin de conexión debajo del componente. */
    private void dibujarEtiquetas(GraphicsContext g, Componente c,
                                  double x, double y, double w, double h) {
        if (c.getTipo() == TipoComponente.MICRO) {
            return; // el micro ya tiene sus propios nombres de pin
        }
        double etiquetaY = y + h + 2;
        g.setTextAlign(TextAlignment.CENTER);
        if (c.getTipo() == TipoComponente.GND) {
            etiquetaY = y + h + 26;
        }
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 11));
        g.setFill(TEXTO);
        g.fillText(c.getEtiquetaLinea1(), x + w / 2, etiquetaY);
        g.setFont(Font.font("Consolas", 11));
        g.setFill(c.getConexion().equals("sin cable") ? Color.web("#E5C07B") : SELECCION);
        g.fillText(c.getEtiquetaLinea2(), x + w / 2, etiquetaY + 13);
    }
}
