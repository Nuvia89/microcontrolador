package simulador.ui.circuito;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.controlador.Controlador;
import simulador.cpu.Ensamblador;
import simulador.cpu.ResultadoEnsamblaje;
import simulador.puertos.PuertosEntradaSalida;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas del editor de circuito interactivo (modelo puro, sin JavaFX).
 *
 * <p>Verifican que el simulador <b>lee las conexiones reales</b>: sin cable no
 * hay efecto, con cable el LED sigue a PORTB, el botón se lee en PIND, el
 * potenciómetro entra por el ADC y las advertencias de alimentación aparecen
 * cuando falta VCC/GND.</p>
 */
class CircuitoTest {

    private Circuito circuito;
    private PuertosEntradaSalida puertos;
    private ResolvedorCircuito resolvedor;
    private Controlador controlador;

    @BeforeEach
    void configurar() {
        controlador = new Controlador();
        puertos = controlador.getPuertos();
        circuito = new Circuito();
        resolvedor = new ResolvedorCircuito(circuito, puertos);
    }

    /** Configura PB0 como salida y escribe {@code valor} en el latch PORTB. */
    private void salirPb0(int valor) {
        AlmacenamientoDatos mem = controlador.getAlmacenamiento();
        int ddr = mem.leerByte(PuertosEntradaSalida.DIR_DDRB);
        mem.escribirByte(PuertosEntradaSalida.DIR_DDRB, ddr | 0x01); // DDRB bit0=1
        int port = mem.leerByte(PuertosEntradaSalida.DIR_PORTB);
        mem.escribirByte(PuertosEntradaSalida.DIR_PORTB,
                (port & 0xFE) | (valor & 0x01));
    }

    @Test
    @DisplayName("El LED se enciende cuando PB0 está en alto y el cátodo en GND")
    void ledSeEnciendeConPb0AltoYGnd() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        Componente gnd = circuito.crear(TipoComponente.GND, 520, 60);
        circuito.conectar(micro.terminal("PB0"), led.terminal("A"));
        circuito.conectar(led.terminal("K"), gnd.terminal("GND"));

        salirPb0(1);
        resolvedor.resolver();

        assertTrue(led.isEncendido(), "PB0=1 y K en GND → LED encendido");
        assertEquals("→ PB0", led.getConexion());
        assertFalse(resolvedor.getAdvertencias().stream()
                .anyMatch(a -> a.contains("LED 1 no funciona")),
                "no debe haber advertencia de alimentación");
    }

    @Test
    @DisplayName("Sin cable no hay efecto: el LED no se enciende aunque PB0=1")
    void sinCableNoHayEfecto() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        Componente gnd = circuito.crear(TipoComponente.GND, 520, 60);
        // sólo el cátodo a GND: el ánodo queda flotando
        circuito.conectar(led.terminal("K"), gnd.terminal("GND"));

        salirPb0(1);
        resolvedor.resolver();

        assertFalse(led.isEncendido(), "ánodo sin cable → apagado");
        assertEquals("→ GND", led.getConexion(),
                "la etiqueta dice a dónde llega (el ánodo sigue sin pin)");
        assertTrue(resolvedor.getAdvertencias().stream()
                        .anyMatch(a -> a.contains("LED 1 no funciona")),
                "debe avisar que falta la alimentación del LED");
    }

    @Test
    @DisplayName("El botón en PD2 se lee en PIND: al pulsar, PD2 va a nivel ALTO")
    void botonEnPd2SeLeeEnPind() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente btn = circuito.crear(TipoComponente.BOTON, 400, 300);
        Componente vcc = circuito.crear(TipoComponente.VCC, 400, 400);
        // Los ejemplos asumen PD2=1 al pulsar → un lado a VCC, otro al pin
        circuito.conectar(micro.terminal("PD2"), btn.terminal("2"));
        circuito.conectar(btn.terminal("1"), vcc.terminal("VCC"));

        // PD2 como entrada (DDR bit 2 = 0) — por defecto lo es
        resolvedor.resolver();
        assertEquals(0, puertos.leerPin(2, 2),
                "sin pulsar la red está flota y el latch está en 0");
        assertEquals(PuertosEntradaSalida.FLUTUANTE,
                puertos.getSenalExterna(2, 2), "no hay fuente en la red");

        btn.setPulsado(true); // el usuario lo pulsa (doble clic)
        resolvedor.resolver();
        assertEquals(1, puertos.leerPin(2, 2), "pulsado → conectado a VCC");
        assertEquals("→ PD2", btn.getConexion());
    }

    @Test
    @DisplayName("El potenciómetro escribe el canal ADC de su pin PC")
    void potenciometroEscribeCanalAdc() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente pot = circuito.crear(TipoComponente.POTENCIOMETRO, 400, 80);
        Componente vcc = circuito.crear(TipoComponente.VCC, 340, 80);
        Componente gnd = circuito.crear(TipoComponente.GND, 340, 180);
        circuito.conectar(pot.terminal("VCC"), vcc.terminal("VCC"));
        circuito.conectar(pot.terminal("GND"), gnd.terminal("GND"));
        circuito.conectar(pot.terminal("W"), micro.terminal("PC2"));

        pot.setValor(1.0); // cursor al máximo
        resolvedor.resolver();

        assertEquals(1023, puertos.leerSenalAnalogica(2), "PC2 = canal 2");
        assertEquals("→ PC2", pot.getConexion());
    }

    @Test
    @DisplayName("La resistencia une dos redes: el LED se enciende por ella")
    void resistenciaUneRedes() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente res = circuito.crear(TipoComponente.RESISTENCIA, 300, 60);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        Componente gnd = circuito.crear(TipoComponente.GND, 520, 60);
        circuito.conectar(micro.terminal("PB0"), res.terminal("1"));
        circuito.conectar(res.terminal("2"), led.terminal("A"));
        circuito.conectar(led.terminal("K"), gnd.terminal("GND"));

        salirPb0(1);
        resolvedor.resolver();

        assertTrue(led.isEncendido(),
                "la resistencia conduce: PB0 → resistencia → LED → GND");
    }

    @Test
    @DisplayName("Al eliminar un componente desaparecen también sus cables")
    void eliminarComponenteQuitaSusCables() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        Componente gnd = circuito.crear(TipoComponente.GND, 520, 60);
        circuito.conectar(micro.terminal("PB0"), led.terminal("A"));
        circuito.conectar(led.terminal("K"), gnd.terminal("GND"));
        assertEquals(2, circuito.getCables().size());

        circuito.eliminar(led);

        assertEquals(0, circuito.getCables().size(),
                "los dos cables del LED deben borrarse");
        assertTrue(circuito.getComponentes().stream()
                .noneMatch(c -> c.getTipo() == TipoComponente.LED));
    }

    @Test
    @DisplayName("Cada componente muestra el pin del micro al que está conectado")
    void etiquetaMuestraElPinConectado() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        Componente gnd = circuito.crear(TipoComponente.GND, 520, 60);
        circuito.conectar(micro.terminal("PB1"), led.terminal("A"));
        circuito.conectar(led.terminal("K"), gnd.terminal("GND"));

        resolvedor.resolver();

        assertEquals("LED 1", led.getEtiquetaLinea1());
        assertEquals("→ PB1", led.getEtiquetaLinea2(),
                "la segunda línea debe decir el pin, no «entrada»");
    }

    @Test
    @DisplayName("La advertencia de alimentación se emite una sola vez")
    void advertenciaNoSeRepite() {
        circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente led = circuito.crear(TipoComponente.LED, 400, 60);
        resolvedor.resolver();
        int primeraVez = resolvedor.getAdvertencias().size();

        resolvedor.resolver();
        resolvedor.resolver();

        assertEquals(primeraVez, resolvedor.getAdvertencias().size(),
                "las advertencias se deduplican en cada resolución");
        assertTrue(primeraVez > 0, "LED sin cablear debe advertir");
        assertNotNull(led.getConexion());
    }

    @Test
    @DisplayName("Los ejemplos precargados construyen su circuito completo")
    void ejemplosConstruyenSuCircuito() {
        String[] ejemplos = {"parpadeo", "boton", "contador", "semaforo",
                "display", "suma", "potenciometro", "interrupcion"};
        for (String nombre : ejemplos) {
            Circuito c = new Circuito();
            c.crear(TipoComponente.MICRO, 40, 40);
            CircuitosEjemplo.construir(c, nombre);
            assertFalse(c.getCables().isEmpty(),
                    "el ejemplo " + nombre + " debe cablear algo");
            assertNotNull(c.micro(), "todo ejemplo conserva el micro");
            // Todas las etiquetas usan el formato "→ PIN" / "raíl …" / "sin cable"
            for (Componente comp : c.getComponentes()) {
                assertNotNull(comp.getEtiquetaLinea2(),
                        "etiqueta de " + comp.getNombreCorto());
            }
        }
    }

    @Test
    @DisplayName("El ejemplo parpadeo cablea LED en PB0 y se enciende con PORTB")
    void ejemploParpadeoFunciona() {
        Circuito c = new Circuito();
        c.crear(TipoComponente.MICRO, 40, 40);
        CircuitosEjemplo.construir(c, "parpadeo");
        ResolvedorCircuito r = new ResolvedorCircuito(c, puertos);

        // Ensambla y ejecuta parpadeo.asm unas instrucciones
        Ensamblador ensamblador = new Ensamblador();
        ResultadoEnsamblaje res = ensamblador.ensamblar("""
                LDI  r16, 0x01
                SBI  DDRB, 0
                OUT  PORTB, r16
                RJMP 0
                """);
        assertTrue(res.esCorrecto(), "el programa de prueba debe ensamblar");
        controlador.cargarPrograma(res.palabras);
        controlador.ejecutar(3); // LDI, SBI, OUT → PB0 en alto

        r.resolver();

        Componente led = null;
        for (Componente comp : c.getComponentes()) {
            if (comp.getTipo() == TipoComponente.LED) {
                led = comp;
            }
        }
        assertNotNull(led, "el ejemplo debe tener un LED");
        assertTrue(led.isEncendido(), "OUT PORTB,1 debe encender el LED en PB0");
        assertEquals("→ PB0", led.getConexion());
    }

    @Test
    @DisplayName("El interruptor cerrado conecta su red (puente eléctrico)")
    void interruptorCerradoUneRedes() {
        Componente micro = circuito.crear(TipoComponente.MICRO, 40, 40);
        Componente sw = circuito.crear(TipoComponente.INTERRUPTOR, 400, 300);
        Componente gnd = circuito.crear(TipoComponente.GND, 400, 400);
        circuito.conectar(micro.terminal("PD3"), sw.terminal("2"));
        circuito.conectar(sw.terminal("1"), gnd.terminal("GND"));

        // Pull-up en PD3 (PORTD bit 3 = 1, DDR = 0): típico interruptor a GND
        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_PORTD, 0x08);

        sw.setCerrado(false);
        resolvedor.resolver();
        assertEquals(1, puertos.leerPin(2, 3),
                "abierto → el pull-up mantiene el pin en alto");

        sw.setCerrado(true);
        resolvedor.resolver();
        assertEquals(0, puertos.leerPin(2, 3), "cerrado → PD3 a GND");
        assertEquals("→ PD3", sw.getConexion());
    }

    // ================== Ejemplos incluidos: circuito + programa ==============

    /** Ensambla y carga en la CPU uno de los .asm de {@code /ejemplos}. */
    private void cargarEjemplo(String nombre) {
        String fuente;
        try (InputStream in = getClass().getResourceAsStream("/ejemplos/" + nombre + ".asm")) {
            assertNotNull(in, "falta el recurso /ejemplos/" + nombre + ".asm");
            fuente = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("no se pudo leer " + nombre + ".asm", e);
        }
        ResultadoEnsamblaje r = new Ensamblador().ensamblar(fuente);
        assertTrue(r.esCorrecto(), nombre + ".asm → "
                + (r.errores.isEmpty() ? "sin errores" : r.errores.get(0).mensaje));
        controlador.cargarPrograma(r.palabras);
    }

    /** Ejecuta hasta que el latch de {@code puerto} valga {@code valor} (máx. 4000 pasos). */
    private void avanzarHasta(int puerto, int valor) {
        for (int i = 0; i < 4000 && puertos.leerLatch(puerto) != valor; i++) {
            controlador.ejecutar(1);
        }
        assertEquals(valor, puertos.leerLatch(puerto),
                "el programa no llegó al valor 0x" + Integer.toHexString(valor));
    }

    /** LEDs del circuito ordenados de arriba abajo (el mismo orden del ejemplo). */
    private List<Componente> ledsDe(Circuito c) {
        List<Componente> leds = new ArrayList<>();
        for (Componente comp : c.getComponentes()) {
            if (comp.getTipo() == TipoComponente.LED) {
                leds.add(comp);
            }
        }
        leds.sort(Comparator.comparingDouble(Componente::getY));
        return leds;
    }

    /** Componente de un tipo concreto (display, etc.). */
    private Componente primeroDe(Circuito c, TipoComponente tipo) {
        for (Componente comp : c.getComponentes()) {
            if (comp.getTipo() == tipo) {
                return comp;
            }
        }
        return null;
    }

    @Test
    @DisplayName("El ejemplo semáforo cablea 3 LEDs de colores en PB0, PB1 y PB2")
    void ejemploSemaforoCableaTresLedsDeColores() {
        Circuito c = new Circuito();
        c.crear(TipoComponente.MICRO, 40, 40);
        CircuitosEjemplo.construir(c, "semaforo");
        ResolvedorCircuito r = new ResolvedorCircuito(c, puertos);
        cargarEjemplo("semaforo");
        controlador.ejecutar(5);          // 3× SBI DDRB + LDI + OUT PORTB
        r.resolver();

        List<Componente> leds = ledsDe(c);
        assertEquals(3, leds.size(), "un LED por fase (3 en total)");
        assertEquals("→ PB0", leds.get(0).getConexion(), "rojo en PB0");
        assertEquals("→ PB1", leds.get(1).getConexion(), "ámbar en PB1");
        assertEquals("→ PB2", leds.get(2).getConexion(), "verde en PB2");

        assertEquals("#FF3B30", leds.get(0).getColor(), "LED rojo");
        assertEquals("#FFCC00", leds.get(1).getColor(), "LED amarillo");
        assertEquals("#34C759", leds.get(2).getColor(), "LED verde");
        assertFalse(leds.get(0).getColor().equals(leds.get(1).getColor()),
                "los tres LEDs deben distinguirse por color");
        assertTrue(r.getAdvertencias().stream()
                        .noneMatch(a -> a.contains("LED") && a.contains("no funciona")),
                "los tres LEDs deben estar correctamente alimentados: "
                        + r.getAdvertencias());
    }

    @Test
    @DisplayName("El semáforo enciende sólo el LED de la fase activa (control independiente)")
    void ejemploSemaforoEnciendeUnLedPorFase() {
        Circuito c = new Circuito();
        c.crear(TipoComponente.MICRO, 40, 40);
        CircuitosEjemplo.construir(c, "semaforo");
        ResolvedorCircuito r = new ResolvedorCircuito(c, puertos);
        cargarEjemplo("semaforo");

        for (int fase = 0; fase < 3; fase++) {
            avanzarHasta(PuertosEntradaSalida.PUERTO_B, 1 << fase);
            r.resolver();

            List<Componente> encendidos = new ArrayList<>();
            for (Componente led : ledsDe(c)) {
                if (led.isEncendido()) {
                    encendidos.add(led);
                }
            }
            assertEquals(1, encendidos.size(),
                    "en la fase " + fase + " sólo debe estar encendido un LED");
            assertEquals("→ PB" + fase, encendidos.get(0).getConexion(),
                    "el LED encendido es el de la fase " + fase);
            assertFalse(controlador.isDetenido(), "el semáforo corre solo");
        }
    }

    @Test
    @DisplayName("El ejemplo display muestra el dígito 1..9 en el display de 7 segmentos")
    void ejemploDisplayMuestraElDigito() {
        Circuito c = new Circuito();
        c.crear(TipoComponente.MICRO, 40, 40);
        CircuitosEjemplo.construir(c, "display");
        ResolvedorCircuito r = new ResolvedorCircuito(c, puertos);
        cargarEjemplo("display");

        for (int digito : new int[]{1, 5, 9}) {
            avanzarHasta(PuertosEntradaSalida.PUERTO_C, digito);
            r.resolver();

            Componente disp = primeroDe(c, TipoComponente.DISPLAY);
            assertNotNull(disp, "el ejemplo debe colocar un display");
            assertEquals(digito, disp.getDigito(),
                    "el display debe mostrar el dígito " + digito);
            assertEquals("→ PC0", disp.getConexion(), "D0 llega a PC0");
            assertTrue(r.getAdvertencias().stream().noneMatch(a -> a.contains("DISPLAY")),
                    "sin advertencias: COM en GND y D0..D3 cableados");
        }
    }

    @Test
    @DisplayName("El ejemplo contador binario enciende los LEDs según la cuenta")
    void ejemploContadorEnciendeLosLeds() {
        Circuito c = new Circuito();
        c.crear(TipoComponente.MICRO, 40, 40);
        CircuitosEjemplo.construir(c, "contador");
        ResolvedorCircuito r = new ResolvedorCircuito(c, puertos);
        cargarEjemplo("contador");

        avanzarHasta(PuertosEntradaSalida.PUERTO_B, 0x05);   // 0101 en binario
        r.resolver();

        List<Componente> leds = ledsDe(c);
        assertEquals(4, leds.size(), "un LED por bit (PB0..PB3)");
        assertTrue(leds.get(0).isEncendido(), "PB0 encendido (bit 0 = 1)");
        assertFalse(leds.get(1).isEncendido(), "PB1 apagado (bit 1 = 0)");
        assertTrue(leds.get(2).isEncendido(), "PB2 encendido (bit 2 = 1)");
        assertFalse(leds.get(3).isEncendido(), "PB3 apagado (bit 3 = 0)");
    }
}
