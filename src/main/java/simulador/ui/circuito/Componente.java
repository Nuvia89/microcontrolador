package simulador.ui.circuito;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Componente colocado en el lienzo (LED, botón, resistencia, display,
 * símbolo de alimentación o el propio microcontrolador).
 *
 * <p>Es una clase de <b>modelo</b>: sólo guarda geometría, estado y
 * terminales. El dibujo lo hace {@link DibujanteCircuito} y el comportamiento
 * eléctrico {@link ResolvedorCircuito}, de modo que esta clase puede
 * probarse sin JavaFX (modo headless).</p>
 *
 * <p>El estado que usa cada tipo:</p>
 * <ul>
 *   <li>{@link TipoComponente#LED}: {@link #isEncendido()} y
 *       {@link #getColor()} (rojo por defecto; el semáforo usa rojo,
 *       amarillo y verde);</li>
 *   <li>{@link TipoComponente#DISPLAY}: {@link #getDigito()} (0–15, −1 apagado);</li>
 *   <li>{@link TipoComponente#BOTON}: {@link #isPulsado()};</li>
 *   <li>{@link TipoComponente#INTERRUPTOR}: {@link #isCerrado()};</li>
 *   <li>{@link TipoComponente#POTENCIOMETRO}: {@link #getValor()} (0–1);</li>
 *   <li>todos: {@link #getConexion()} con el pin al que está conectado.</li>
 * </ul>
 */
public final class Componente {

    private final TipoComponente tipo;
    private final int indice;
    private final List<Terminal> terminales = new ArrayList<>();

    private double x;
    private double y;
    private boolean seleccionado;

    // ------------------------------- Estado ---------------------------------
    private boolean encendido;          // LED
    private String color = "#FF5B5B";   // LED: color de la bombilla (#RRGGBB)
    private int digito = -1;            // display (0–15, −1 = apagado)
    private boolean pulsado;            // botón
    private boolean cerrado;            // interruptor
    private double valor = 0.5;         // potenciómetro (0 = GND, 1 = VCC)
    private String conexion = "sin cable";

    Componente(TipoComponente tipo, int indice, double x, double y) {
        this.tipo = tipo;
        this.indice = indice;
        this.x = x;
        this.y = y;
        crearTerminales();
    }

    // ------------------------------ Terminales -------------------------------
    /** Crea los terminales del componente según su tipo. */
    private void crearTerminales() {
        switch (tipo) {
            case LED -> {
                t("A", 2, 22);          // ánodo (izquierda)
                t("K", 68, 22);         // cátodo (derecha)
            }
            case RESISTENCIA -> {
                t("1", 0, 12);
                t("2", 64, 12);
            }
            case BOTON, INTERRUPTOR -> {
                t("1", 0, 20);
                t("2", 70, 20);
            }
            case POTENCIOMETRO -> {
                t("VCC", 0, 14);
                t("GND", 0, 50);
                t("W", 76, 32);         // cursor
            }
            case DISPLAY -> {
                t("D0", 0, 30);
                t("D1", 0, 50);
                t("D2", 0, 70);
                t("D3", 0, 90);
                t("COM", 42, 112);      // común (cátodo común)
            }
            case VCC -> rail("VCC", 17, 30, Terminal.Alimentacion.VCC);
            case GND -> rail("GND", 17, 0, Terminal.Alimentacion.GND);
            case MICRO -> {
                // Lado izquierdo: PB0..PB5 y PD0..PD7
                String[] izq = {"PB0", "PB1", "PB2", "PB3", "PB4", "PB5",
                        "PD0", "PD1", "PD2", "PD3", "PD4", "PD5", "PD6", "PD7"};
                for (int i = 0; i < izq.length; i++) {
                    pin(izq[i], 0, 20 + i * 26.0);
                }
                // Lado derecho: PC0..PC5, VCC y GND
                String[] der = {"PC0", "PC1", "PC2", "PC3", "PC4", "PC5"};
                for (int i = 0; i < der.length; i++) {
                    pin(der[i], 240, 20 + i * 26.0);
                }
                railPin("VCC", 240, 20 + 6 * 26.0, Terminal.Alimentacion.VCC);
                railPin("GND", 240, 20 + 7 * 26.0, Terminal.Alimentacion.GND);
            }
        }
    }

    private void t(String nombre, double dx, double dy) {
        terminales.add(new Terminal(this, nombre, dx, dy, -1, -1,
                Terminal.Alimentacion.NINGUNO));
    }

    private void rail(String nombre, double dx, double dy,
                      Terminal.Alimentacion alimentacion) {
        terminales.add(new Terminal(this, nombre, dx, dy, -1, -1, alimentacion));
    }

    /** Terminal que además es pin de E/S del micro. */
    private void pin(String nombre, double dx, double dy) {
        char puerto = nombre.charAt(1);          // 'B', 'C' o 'D'
        int p = puerto == 'B' ? 0 : (puerto == 'C' ? 1 : 2);
        int bit = nombre.charAt(2) - '0';
        terminales.add(new Terminal(this, nombre, dx, dy, p, bit,
                Terminal.Alimentacion.NINGUNO));
    }

    /** Pin de alimentación del micro (VCC/GND): raíl global y pin a la vez. */
    private void railPin(String nombre, double dx, double dy,
                         Terminal.Alimentacion alimentacion) {
        terminales.add(new Terminal(this, nombre, dx, dy, -1, -1, alimentacion));
    }

    /** Terminal por nombre ("A", "K", "PB0"…), o {@code null} si no existe. */
    public Terminal terminal(String nombre) {
        for (Terminal t : terminales) {
            if (t.getNombre().equals(nombre)) {
                return t;
            }
        }
        return null;
    }

    public List<Terminal> getTerminales() {
        return Collections.unmodifiableList(terminales);
    }

    /**
     * Terminal más cercano a un punto del lienzo.
     * @param radio distancia máxima (en coordenadas lógicas)
     */
    public Terminal terminalEn(double px, double py, double radio) {
        Terminal mejor = null;
        double mejorDistancia = radio;
        for (Terminal t : terminales) {
            double d = Math.hypot(t.getX() - px, t.getY() - py);
            if (d <= mejorDistancia) {
                mejorDistancia = d;
                mejor = t;
            }
        }
        return mejor;
    }

    // ------------------------------ Geometría -------------------------------
    public TipoComponente getTipo() {
        return tipo;
    }

    public int getIndice() {
        return indice;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    public double getAncho() {
        return tipo.getAncho();
    }

    public double getAlto() {
        return tipo.getAlto();
    }

    public void mover(double dx, double dy) {
        this.x += dx;
        this.y += dy;
    }

    public void situar(double nx, double ny) {
        this.x = nx;
        this.y = ny;
    }

    /** ¿Contiene el punto (caja del componente)? */
    public boolean contiene(double px, double py) {
        return px >= x && px <= x + getAncho() && py >= y && py <= y + getAlto();
    }

    public boolean isSeleccionado() {
        return seleccionado;
    }

    public void setSeleccionado(boolean seleccionado) {
        this.seleccionado = seleccionado;
    }

    // -------------------------------- Estado --------------------------------
    public boolean isEncendido() {
        return encendido;
    }

    public void setEncendido(boolean encendido) {
        this.encendido = encendido;
    }

    /**
     * Color de la bombilla del LED en hexadecimal ({@code #RRGGBB}).
     * Por defecto rojo; el ejemplo del semáforo usa rojo, amarillo y verde.
     * Un valor no válido se ignora (se conserva el anterior).
     */
    public String getColor() {
        return color;
    }

    public void setColor(String color) {
        if (color != null && color.matches("(?i)#[0-9a-f]{6}")) {
            this.color = color.toUpperCase();
        }
    }

    /** Dígito que muestra el display (0–15) o −1 si está apagado. */
    public int getDigito() {
        return digito;
    }

    public void setDigito(int digito) {
        this.digito = digito;
    }

    public boolean isPulsado() {
        return pulsado;
    }

    public void setPulsado(boolean pulsado) {
        this.pulsado = pulsado;
    }

    public boolean isCerrado() {
        return cerrado;
    }

    public void setCerrado(boolean cerrado) {
        this.cerrado = cerrado;
    }

    /** Posición del cursor del potenciómetro: 0 = GND, 1 = VCC. */
    public double getValor() {
        return valor;
    }

    public void setValor(double valor) {
        this.valor = Math.max(0, Math.min(1, valor));
    }

    /** Pin (o pines) del micro al que está conectado, o "sin cable". */
    public String getConexion() {
        return conexion;
    }

    public void setConexion(String conexion) {
        this.conexion = conexion == null || conexion.isBlank() ? "sin cable" : conexion;
    }

    // ------------------------------ Etiquetas -------------------------------
    /** Nombre corto del componente: "LED 1", "BOTÓN 2", "VCC 5V"… */
    public String getNombreCorto() {
        return switch (tipo) {
            case MICRO -> "ATmega328P";
            case VCC -> "VCC 5V";
            case GND -> "GND";
            case POTENCIOMETRO -> "POT " + indice;
            case DISPLAY -> "DISPLAY " + indice;
            case RESISTENCIA -> "RESISTENCIA " + indice;
            default -> tipo.getNombre().toUpperCase() + " " + indice;
        };
    }

    /** Primera línea de la etiqueta del componente. */
    public String getEtiquetaLinea1() {
        return getNombreCorto();
    }

    /** Segunda línea: el pin al que está conectado (o "sin cable"). */
    public String getEtiquetaLinea2() {
        return conexion;
    }

    @Override
    public String toString() {
        return getNombreCorto() + "@" + (int) x + "," + (int) y;
    }
}
