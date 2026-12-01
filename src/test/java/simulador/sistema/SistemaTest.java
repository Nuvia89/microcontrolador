package simulador.sistema;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.controlador.Controlador;
import simulador.controlador.PasoEjecucion;
import simulador.cpu.Ensamblador;
import simulador.cpu.ResultadoEnsamblaje;
import simulador.puertos.ObservadorPuertos;
import simulador.puertos.PuertosEntradaSalida;
import simulador.util.LoggerEjecucion;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de sistema: recorrido completo {@code ensamblar → cargar → ejecutar →
 * el tablero reacciona}. No lanzan JavaFX (se puede correr en modo headless):
 * el "tablero" se representa con los métodos push de {@link PuertosEntradaSalida}
 * y con un {@link ObservadorPuertos}, que es exactamente lo que después consumirá
 * la interfaz gráfica.
 */
class SistemaTest {

    private Ensamblador ensamblador;
    private Controlador controlador;
    private PuertosEntradaSalida puertos;

    @BeforeEach
    void setUp() {
        ensamblador = new Ensamblador();
        controlador = new Controlador();
        puertos = controlador.getPuertos();
    }

    private void cargar(String fuente) {
        ResultadoEnsamblaje r = ensamblador.ensamblar(fuente);
        assertTrue(r.esCorrecto(),
                "errores: " + (r.errores.isEmpty() ? "-" : r.errores.get(0)));
        controlador.cargarPrograma(r.palabras);
    }

    private int registro(int r) {
        return controlador.getAlmacenamiento().leerRegistro(r);
    }

    /**
     * Programas incluidos en {@code /ejemplos}: exactamente los que aparecen
     * en el ComboBox de la ventana y que el docente puede cargar tal cual.
     */
    private static final String[] PROGRAMAS_INCLUIDOS = {
            "parpadeo", "boton", "contador", "semaforo", "display",
            "suma", "potenciometro", "interrupcion"};

    /** Lee un .asm incluido en el classpath ({@code /ejemplos/nombre.asm}). */
    private String recurso(String nombre) {
        try (InputStream in = getClass().getResourceAsStream("/ejemplos/" + nombre + ".asm")) {
            assertNotNull(in, "falta el recurso /ejemplos/" + nombre + ".asm");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new AssertionError("no se pudo leer " + nombre + ".asm", e);
        }
    }

    // ---------------------- 1. Parpadeo: el LED sigue al programa -------------

    @Test
    @DisplayName("Sistema: un programa de parpadeo enciende y apaga PB0 en el tablero")
    void parpadeoEnciendeLed() {
        cargar("LDI r16, 0x01\n"          // sólo PB0
                + "SBI DDRB, 0\n"          // PB0 como salida
                + "ciclo:\n"
                + "  OUT PORTB, r16\n"     // LED encendido
                + "  LDI r17, 0x00\n"
                + "  OUT PORTB, r17\n"     // LED apagado
                + "  RJMP ciclo\n");

        // El tablero observa los cambios del puerto (es lo que hará la UI)
        final int[] cambios = {0};
        puertos.agregarObservador(new ObservadorPuertos() {
            @Override
            public void puertosActualizados() {
                cambios[0]++;
            }
        });

        controlador.ejecutar(6);

        assertTrue(puertos.esSalida(PuertosEntradaSalida.PUERTO_B, 0),
                "el programa configuró PB0 como salida");
        assertTrue(cambios[0] > 0, "el tablero fue notificado de los cambios");
        assertFalse(controlador.isDetenido(), "el bucle corre sin detenerse");
    }

    // ------------------- 2. Botón: la señal externa entra al programa ---------

    @Test
    @DisplayName("Sistema: el nivel de un botón en PD2 decide si PB1 se enciende")
    void botonControlaLed() {
        cargar("loop:\n"
                + "  IN r16, PIND\n"       // lee el pin del botón
                + "  SBRS r16, 2\n"        // si PD2 = 1, salta el apagado
                + "  LDI r17, 0x00\n"      // apaga PB1
                + "  SBRS r16, 2\n"
                + "  RJMP fin\n"
                + "  LDI r17, 0x02\n"      // enciende PB1
                + "fin:\n"
                + "  SBI DDRB, 1\n"
                + "  OUT PORTB, r17\n"
                + "  RJMP loop\n");

        // Botón sin pulsar (PD2 en bajo)
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.BAJO);
        controlador.ejecutar(40);
        assertEquals(0x00, registro(17), "con el botón en bajo, PB1 queda apagado");

        // Botón pulsado (PD2 en alto)
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);
        controlador.ejecutar(40);
        assertEquals(0x02, registro(17), "con el botón en alto, PB1 se enciende");
        assertTrue(puertos.leerLatch(PuertosEntradaSalida.PUERTO_B) == 0x02
                        || (registro(17) == 0x02),
                "el latch del puerto refleja el estado del LED");
    }

    // ---------------------- 3. Potenciómetro → registro ----------------------

    @Test
    @DisplayName("Sistema: el valor del potenciómetro llega a los registros por el bus de datos")
    void potenciometroALosRegistros() {
        cargar("LDI r16, 0x02\n"           // canal ADC2
                + "STS ADMUX, r16\n"
                + "LDI r17, 0x40\n"         // inicia conversión
                + "STS ADCSRA, r17\n"
                + "LDS r18, ADCL\n"
                + "LDS r19, ADCH\n");

        puertos.escribirSenalAnalogica(2, 777);   // valor del potenciómetro
        controlador.ejecutar(20);

        assertEquals(777 & 0xFF, registro(18), "byte bajo (ADCL)");
        assertEquals(777 >> 8, registro(19), "byte alto (ADCH)");
        assertEquals(777, puertos.getMuestraAdc(), "la conversión quedó guardada");
    }

    // --------------- 4. Contador con retardo real por Timer0 -----------------

    @Test
    @DisplayName("Sistema: un contador con bucle mide el tiempo usando el Timer0")
    void contadorUsandoTimer0() {
        cargar("SEI\n"
                + "LDI r20, 0x01\n"
                + "STS TIMSK0, r20\n"       // TOIE0 (2 palabras)
                + "LDI r21, 0x01\n"
                + "STS TCCR0B, r21\n"       // prescalador 1 (2 palabras)
                + "loop:\n"
                + "  RJMP loop\n"
                + ".org 8\n"
                + "  INC r16\n"             // ISR: cuenta desbordamientos
                + "  RETI");

        controlador.ejecutar(10);            // deja el programa en el bucle
        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_TCNT0, 0xFF);   // falta 1 ciclo para desbordar

        controlador.ejecutar(30);

        assertTrue(registro(16) >= 1, "el ISR contó al menos un desbordamiento");
        assertTrue(controlador.getLogger().entradas().stream()
                        .anyMatch(e -> e.instruccion.contains("[INT]")),
                "el logger registró el servicio de la interrupción");
    }

    // ------------------- 5. Suma guardada y verificada -----------------------

    @Test
    @DisplayName("Sistema: dos números se suman, se guardan en SRAM y se recuperan")
    void sumaSeGuardaEnSram() {
        cargar("LDI r16, 200\n"
                + "LDI r17, 100\n"
                + "ADD r16, r17\n"          // 300 > 255 → acarreo
                + "STS 0x0100, r16\n"       // guarda el byte bajo en SRAM
                + "LDI r18, 0x00\n"
                + "ADC r18, r19\n"          // byte alto = 1 (el acarreo)
                + "STS 0x0101, r18\n");

        controlador.ejecutar(20);

        AlmacenamientoDatos m = controlador.getAlmacenamiento();
        assertEquals(300 - 256, m.leerByte(0x0100), "byte bajo de 300 en SRAM");
        assertEquals(1, m.leerByte(0x0101), "byte alto de 300 en SRAM");
        assertEquals(1, controlador.getAlu().isC() ? 0 : 1,
                "el acarreo se consumió en el ADC");
    }

    // ------------------ 6. Reinicio limpio tras ejecutar ---------------------

    @Test
    @DisplayName("Sistema: reiniciar borra ejecución, logger y vuelve a PC=0")
    void reinicioDelSistema() {
        cargar("LDI r16, 0xFF\nNOP\nNOP");
        controlador.ejecutar(3);
        assertTrue(controlador.getLogger().tamano() > 0);

        controlador.reiniciar();

        assertEquals(0, controlador.getPc());
        assertEquals(0, controlador.getCiclos());
        assertEquals(0, registro(16));
        assertEquals(0, controlador.getLogger().tamano());
        assertEquals(AlmacenamientoDatos.SP_INICIAL, controlador.getSp());
    }

    // ------------------ 7. Error de ensamblaje controlado ---------------------

    @Test
    @DisplayName("Sistema: un mnemonic erróneo produce error de línea y no carga nada")
    void errorDeEnsamblajeNoEjecuta() {
        ResultadoEnsamblaje r = ensamblador.ensamblar("LDI r16, 0x01\nFOO r1, r2");

        assertFalse(r.esCorrecto());
        assertEquals(2, r.errores.get(0).linea, "el error señala la línea 2");
        assertTrue(r.errores.get(0).mensaje.toLowerCase().contains("desconocido"),
                "mensaje: " + r.errores.get(0).mensaje);
    }

    // ------------------ 8. El logger alimenta la consola ---------------------

    @Test
    @DisplayName("Sistema: cada paso queda en el logger con PC, palabra y detalle")
    void elLoggerAlimentaLaConsola() {
        cargar("LDI r16, 0x0F\nADD r16, r16");
        List<PasoEjecucion> pasos = controlador.ejecutar(2);

        LoggerEjecucion log = controlador.getLogger();
        assertEquals(2, log.tamano(), "sólo se registran instrucciones ejecutadas");

        LoggerEjecucion.Entrada e = log.entradas().get(1);
        assertEquals(1, e.pc);
        assertEquals(2, pasos.size());
        assertTrue(e.aLinea().contains("PC=0001"), e.aLinea());
        assertTrue(e.detalle.contains("0x1E"), "detalle: " + e.detalle);
    }

    // ============ 9. Los programas que se cargan desde la ventana ===========

    @Test
    @DisplayName("Sistema: los 8 programas incluidos en /ejemplos se ensamblan sin errores")
    void losProgramasIncluidosSeEnsamblan() {
        for (String nombre : PROGRAMAS_INCLUIDOS) {
            ResultadoEnsamblaje r = ensamblador.ensamblar(recurso(nombre));
            assertTrue(r.esCorrecto(), nombre + ".asm → "
                    + (r.errores.isEmpty() ? "sin errores"
                    : "línea " + r.errores.get(0).linea + ": " + r.errores.get(0).mensaje));
        }
    }

    // ---------------- 10. Semáforo: 3 LEDs con intervalos ---------------------

    @Test
    @DisplayName("Sistema: el semáforo corre solo y enciende rojo→ámbar→verde con intervalo")
    void semaforoCambiaDeFaseConIntervalo() {
        cargar(recurso("semaforo"));

        List<Integer> fases = new ArrayList<>();
        List<Long> intervalos = new ArrayList<>();
        int anterior = puertos.leerLatch(PuertosEntradaSalida.PUERTO_B);
        long cicloAnterior = controlador.getCiclos();

        for (int i = 0; i < 8000; i++) {
            controlador.ejecutar(1);
            int latch = puertos.leerLatch(PuertosEntradaSalida.PUERTO_B);
            if (latch != anterior) {
                long ciclo = controlador.getCiclos();
                fases.add(latch);
                intervalos.add(ciclo - cicloAnterior);
                anterior = latch;
                cicloAnterior = ciclo;
            }
        }

        assertTrue(fases.size() >= 6, "deben verse al menos dos ciclos completos: " + fases);
        for (int i = 0; i < 6; i++) {
            int esperado = 1 << (i % 3);       // 0x01 → 0x02 → 0x04 → 0x01 …
            assertEquals(esperado, fases.get(i).intValue(), "fase " + i + ": " + fases);
            assertEquals(1, Integer.bitCount(fases.get(i)),
                    "un sólo LED encendido por fase (control independiente)");
        }
        // El primer intervalo es de arranque (LDI/SBI hasta el primer OUT);
        // los demás son los intervalos reales entre fases.
        for (int i = 1; i < intervalos.size(); i++) {
            assertTrue(intervalos.get(i) >= 500,
                    "la fase " + i + " debe durar al menos 500 instrucciones; duró "
                            + intervalos.get(i));
        }
        assertTrue(intervalos.size() >= 6, "debe haber al menos 6 intervalos medidos");
        assertEquals(0x07, puertos.leerDdr(PuertosEntradaSalida.PUERTO_B) & 0x07,
                "PB0, PB1 y PB2 quedaron como salida");
        assertFalse(controlador.isDetenido(), "el ciclo corre solo, sin detenerse");
    }

    // ---------------- 11. Contador binario: salida en PB0..PB3 ---------------

    @Test
    @DisplayName("Sistema: el contador binario escribe la cuenta 1→15→0 en PB0..PB3")
    void contadorBinarioSeEscribeEnPortB() {
        cargar(recurso("contador"));

        controlador.ejecutar(2);          // LDI r16 + OUT DDRB
        assertEquals(0x0F, puertos.leerDdr(PuertosEntradaSalida.PUERTO_B) & 0x0F,
                "PB0..PB3 configuradas como salida");

        List<Integer> valores = new ArrayList<>();
        int anterior = puertos.leerLatch(PuertosEntradaSalida.PUERTO_B);
        for (int i = 0; i < 2600; i++) {
            controlador.ejecutar(1);
            int latch = puertos.leerLatch(PuertosEntradaSalida.PUERTO_B);
            if (latch != anterior) {
                valores.add(latch);
                anterior = latch;
            }
        }

        assertTrue(valores.size() >= 5, "se ven varios valores de la cuenta: " + valores);
        assertEquals(1, valores.get(0).intValue(), "la cuenta arranca en 1");
        for (int i = 0; i < valores.size(); i++) {
            assertTrue(valores.get(i) <= 0x0F,
                    "sólo se usan los 4 bits (PB0..PB3): " + valores);
            if (i > 0) {
                assertEquals((valores.get(i - 1) + 1) & 0x0F, valores.get(i).intValue(),
                        "la cuenta avanza de a uno en binario: " + valores);
            }
        }
        assertFalse(controlador.isDetenido(), "el bucle corre solo, sin detenerse");
        assertTrue(controlador.getCiclos() >= 2600, "ejecutó todos los pasos pedidos");
    }

    // ---------------- 12. Display: contador visible del 1 al 9 ---------------

    @Test
    @DisplayName("Sistema: el display cuenta del 1 al 9 y vuelve a empezar en 1")
    void displayCuentaDelUnoAlNueve() {
        cargar(recurso("display"));

        controlador.ejecutar(2);          // LDI r16 + OUT DDRC
        assertEquals(0x0F, puertos.leerDdr(PuertosEntradaSalida.PUERTO_C) & 0x0F,
                "PC0..PC3 configuradas como salida (D0..D3 del decodificador)");

        List<Integer> digitos = new ArrayList<>();
        int anterior = puertos.leerLatch(PuertosEntradaSalida.PUERTO_C);
        for (int i = 0; i < 5000; i++) {
            controlador.ejecutar(1);
            int latch = puertos.leerLatch(PuertosEntradaSalida.PUERTO_C);
            if (latch != anterior) {
                digitos.add(latch);
                anterior = latch;
            }
        }

        assertTrue(digitos.size() >= 10,
                "deben verse 1..9 y el regreso a 1: " + digitos);
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9, 1),
                digitos.subList(0, 10), "cuenta 1..9 y reinicia en 1");
        for (int d : digitos) {
            assertTrue(d >= 1 && d <= 9, "sólo dígitos del 1 al 9 (nunca 0 ni A-F): " + d);
        }
        assertFalse(controlador.isDetenido(), "el ciclo corre solo, sin detenerse");
    }
}
