package simulador.ui.circuito;

/**
 * Circuitos de ejemplo que se colocan automáticamente al elegir un programa
 * en el ComboBox de la barra superior.
 *
 * <p>Cada método vacía el lienzo (deja el micro), coloca los componentes,
 * cablea los terminales y devuelve el circuito listo para usar. El usuario
 * puede modificarlo después.</p>
 *
 * <p>Los pines usados coinciden con los de los programas en
 * {@code src/main/resources/ejemplos/*.asm}:</p>
 * <ul>
 *   <li>{@code parpadeo.asm} → LED en PB0;</li>
 *   <li>{@code boton.asm} → LED en PB1, botón en PD2;</li>
 *   <li>{@code contador.asm} → 4 LEDs en PB0..PB3 (contador binario);</li>
 *   <li>{@code semaforo.asm} → 3 LEDs de colores en PB0..PB2 (semáforo);</li>
 *   <li>{@code display.asm} → display 7 seg con D0..D3 en PC0..PC3 y COM a GND;</li>
 *   <li>{@code suma.asm} → sin E/S (muestra resultados en consola);</li>
 *   <li>{@code potenciometro.asm} → potenciómetro en PC2 (ADC2);</li>
 *   <li>{@code interrupcion.asm} → botón en PD2 (INT0).</li>
 * </ul>
 */
public final class CircuitosEjemplo {

    private CircuitosEjemplo() {
    }

    /**
     * Construye el circuito del ejemplo dado.
     *
     * @param nombreEjemplo clave del ejemplo ("parpadeo", "boton", …)
     * @return el mismo circuito recibido, ya poblado
     */
    public static Circuito construir(Circuito circuito, String nombreEjemplo) {
        circuito.limpiar();
        Componente micro = circuito.micro();
        if (micro == null) {
            micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        } else {
            micro.situar(40, 40);
        }
        switch (nombreEjemplo) {
            case "parpadeo" -> parpadeo(circuito, micro);
            case "boton" -> boton(circuito, micro);
            case "contador" -> contador(circuito, micro);
            case "semaforo" -> semaforo(circuito, micro);
            case "display" -> display(circuito, micro);
            case "suma" -> suma(circuito, micro);
            case "potenciometro" -> potenciometro(circuito, micro);
            case "interrupcion" -> interrupcion(circuito, micro);
            default -> { /* sin circuito: sólo el micro */ }
        }
        circuito.setModificado(false);
        circuito.notificar();
        return circuito;
    }

    /** parpadeo.asm: LED en PB0 (OUT PORTB). */
    private static void parpadeo(Circuito c, Componente micro) {
        Componente led = c.crear(TipoComponente.LED, 420, 60);
        Componente gnd = c.crear(TipoComponente.GND, 420, 180);
        c.conectar(micro.terminal("PB0"), led.terminal("A"));
        c.conectar(led.terminal("K"), gnd.terminal("GND"));
    }

    /** boton.asm: LED en PB1 + botón en PD2 con un lado a GND. */
    private static void boton(Circuito c, Componente micro) {
        Componente led = c.crear(TipoComponente.LED, 420, 60);
        Componente gnd = c.crear(TipoComponente.GND, 420, 180);
        Componente btn = c.crear(TipoComponente.BOTON, 320, 300);
        Componente gnd2 = c.crear(TipoComponente.GND, 320, 380);
        c.conectar(micro.terminal("PB1"), led.terminal("A"));
        c.conectar(led.terminal("K"), gnd.terminal("GND"));
        c.conectar(micro.terminal("PD2"), btn.terminal("2"));
        c.conectar(btn.terminal("1"), gnd2.terminal("GND"));
    }

    /** contador.asm: 4 LEDs en PB0..PB3 (contador binario visible). */
    private static void contador(Circuito c, Componente micro) {
        String[] pines = {"PB0", "PB1", "PB2", "PB3"};
        for (int i = 0; i < pines.length; i++) {
            Componente led = c.crear(TipoComponente.LED, 420, 50 + i * 70);
            Componente gnd = c.crear(TipoComponente.GND, 540, 50 + i * 70);
            c.conectar(micro.terminal(pines[i]), led.terminal("A"));
            c.conectar(led.terminal("K"), gnd.terminal("GND"));
        }
    }

    /**
     * semaforo.asm: tres LEDs de colores con control independiente, uno por
     * pin (PB0 rojo, PB1 amarillo, PB2 verde), cada uno con su GND.
     */
    private static void semaforo(Circuito c, Componente micro) {
        String[] pines = {"PB0", "PB1", "PB2"};
        String[] colores = {"#FF3B30", "#FFCC00", "#34C759"};   // rojo, ámbar, verde
        for (int i = 0; i < pines.length; i++) {
            Componente led = c.crear(TipoComponente.LED, 420, 50 + i * 80);
            led.setColor(colores[i]);
            Componente gnd = c.crear(TipoComponente.GND, 540, 50 + i * 80);
            c.conectar(micro.terminal(pines[i]), led.terminal("A"));
            c.conectar(led.terminal("K"), gnd.terminal("GND"));
        }
    }

    /** display.asm: display de 7 seg (decodificador hex) en PC0..PC3 y COM a GND. */
    private static void display(Circuito c, Componente micro) {
        Componente disp = c.crear(TipoComponente.DISPLAY, 430, 70);
        Componente gnd = c.crear(TipoComponente.GND, 430, 250);
        String[] pines = {"PC0", "PC1", "PC2", "PC3"};
        for (int i = 0; i < pines.length; i++) {
            c.conectar(micro.terminal(pines[i]), disp.terminal("D" + i));
        }
        c.conectar(disp.terminal("COM"), gnd.terminal("GND"));
    }

    /** suma.asm: sin E/S, sólo el micro (resultado en la consola). */
    private static void suma(Circuito c, Componente micro) {
        Componente gnd = c.crear(TipoComponente.GND, 320, 480);
        c.conectar(micro.terminal("GND"), gnd.terminal("GND"));
    }

    /** potenciometro.asm: potenciómetro con cursor en PC2 (ADC2). */
    private static void potenciometro(Circuito c, Componente micro) {
        Componente pot = c.crear(TipoComponente.POTENCIOMETRO, 420, 80);
        Componente vcc = c.crear(TipoComponente.VCC, 420, 180);
        Componente gnd = c.crear(TipoComponente.GND, 420, 260);
        c.conectar(pot.terminal("VCC"), vcc.terminal("VCC"));
        c.conectar(pot.terminal("GND"), gnd.terminal("GND"));
        c.conectar(pot.terminal("W"), micro.terminal("PC2"));
    }

    /** interrupcion.asm: botón en PD2 (INT0) con un lado a GND. */
    private static void interrupcion(Circuito c, Componente micro) {
        Componente btn = c.crear(TipoComponente.BOTON, 320, 300);
        Componente gnd = c.crear(TipoComponente.GND, 320, 380);
        c.conectar(micro.terminal("PD2"), btn.terminal("2"));
        c.conectar(btn.terminal("1"), gnd.terminal("GND"));
    }
}
