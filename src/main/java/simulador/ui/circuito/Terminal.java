package simulador.ui.circuito;

/**
 * Terminal (punto de conexión) de un componente o pin del microcontrolador.
 *
 * <p>Guarda su posición <b>relativa</b> al origen del componente; la posición
 * absoluta en el lienzo la calcula {@link Componente#posicionDe(Terminal)}.</p>
 *
 * <p>Un terminal puede ser además:</p>
 * <ul>
 *   <li><b>pin del micro</b> ({@link #esPinMcu()}): tiene puerto (B=0, C=1, D=2)
 *       y bit, de modo que el resolvedor pueda leer/escribir el puerto;</li>
 *   <li><b>de alimentación</b> ({@link #getAlimentacion()}): los terminales VCC
 *       y GND están todos unidos entre sí (raíles globales), igual que en un
 *       simulador de circuitos real.</li>
 * </ul>
 *
 * <p>{@link #getNivel()} es <em>transitorio</em>: lo escribe el resolvedor con
 * el nivel lógico de la red a la que pertenece (útil para colorear los cables).</p>
 */
public final class Terminal {

    /** Raíl de alimentación al que puede pertenecer un terminal. */
    public enum Alimentacion {
        NINGUNO, VCC, GND
    }

    private final Componente duenio;
    private final String nombre;
    private final double dx;
    private final double dy;
    private final int puerto;
    private final int bit;
    private final Alimentacion alimentacion;

    /** Nivel lógico de la red (lo pone el resolvedor): -1 flotante, 0 bajo, 1 alto. */
    private int nivel = -1;

    /** Padre en el union-find de redes (lo usa {@link Circuito.Redes}). */
    private Terminal raiz;

    Terminal getRaiz() {
        return raiz != null ? raiz : this;
    }

    void setRaiz(Terminal raiz) {
        this.raiz = raiz;
    }

    Terminal(Componente duenio, String nombre, double dx, double dy,
             int puerto, int bit, Alimentacion alimentacion) {
        this.duenio = duenio;
        this.nombre = nombre;
        this.dx = dx;
        this.dy = dy;
        this.puerto = puerto;
        this.bit = bit;
        this.alimentacion = alimentacion;
    }

    public Componente getDuenio() {
        return duenio;
    }

    /** Nombre visible: "A", "K", "PB0", "VCC", "COM"… */
    public String getNombre() {
        return nombre;
    }

    public double getDx() {
        return dx;
    }

    public double getDy() {
        return dy;
    }

    /** Posición absoluta en el lienzo (coordenada X). */
    public double getX() {
        return duenio.getX() + dx;
    }

    /** Posición absoluta en el lienzo (coordenada Y). */
    public double getY() {
        return duenio.getY() + dy;
    }

    /** {@code true} si es un pin de E/S del ATmega328P. */
    public boolean esPinMcu() {
        return puerto >= 0;
    }

    /** Puerto del pin: 0 = B, 1 = C, 2 = D (o −1 si no es pin del micro). */
    public int getPuerto() {
        return puerto;
    }

    /** Bit dentro del puerto (0–7), o −1 si no es pin del micro. */
    public int getBit() {
        return bit;
    }

    /** Raíl de alimentación (VCC/GND) o {@link Alimentacion#NINGUNO}. */
    public Alimentacion getAlimentacion() {
        return alimentacion;
    }

    public boolean esVcc() {
        return alimentacion == Alimentacion.VCC;
    }

    public boolean esGnd() {
        return alimentacion == Alimentacion.GND;
    }

    public int getNivel() {
        return nivel;
    }

    public void setNivel(int nivel) {
        this.nivel = nivel;
    }

    /** Nombre del pin del micro al que equivale (p. ej. "PB0"), o el propio nombre. */
    public String getEtiquetaPin() {
        return esPinMcu() ? nombre : (esVcc() ? "VCC" : esGnd() ? "GND" : nombre);
    }

    @Override
    public String toString() {
        return duenio.getNombreCorto() + "." + nombre;
    }
}
