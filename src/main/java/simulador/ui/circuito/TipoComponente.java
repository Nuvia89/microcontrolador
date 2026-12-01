package simulador.ui.circuito;

/**
 * Tipos de componente que reconoce el editor de circuitos, con su geometría
 * nominal (en coordenadas lógicas del lienzo) y si aparecen en la paleta.
 *
 * <p>El microcontrolador ({@link #MICRO}) no está en la paleta: siempre existe
 * en el lienzo, porque es el elemento al que se conectan los cables.</p>
 */
public enum TipoComponente {

    MICRO("ATmega328P", 240, 400, false),
    LED("LED", 70, 44, true),
    BOTON("Botón", 70, 40, true),
    INTERRUPTOR("Interruptor", 70, 40, true),
    POTENCIOMETRO("Potenciómetro", 76, 64, true),
    RESISTENCIA("Resistencia", 64, 24, true),
    DISPLAY("Display 7 seg", 84, 112, true),
    VCC("VCC 5 V", 34, 30, true),
    GND("GND", 34, 26, true);

    private final String nombre;
    private final double ancho;
    private final double alto;
    private final boolean enPaleta;

    TipoComponente(String nombre, double ancho, double alto, boolean enPaleta) {
        this.nombre = nombre;
        this.ancho = ancho;
        this.alto = alto;
        this.enPaleta = enPaleta;
    }

    /** Nombre para mostrar en la paleta. */
    public String getNombre() {
        return nombre;
    }

    public double getAncho() {
        return ancho;
    }

    public double getAlto() {
        return alto;
    }

    /** {@code true} si el usuario puede colocarlo desde la paleta. */
    public boolean enPaleta() {
        return enPaleta;
    }
}
