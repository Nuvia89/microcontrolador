package simulador.controlador;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.cpu.Ensamblador;
import simulador.cpu.ResultadoEnsamblaje;
import simulador.puertos.PuertosEntradaSalida;
import simulador.util.LoggerEjecucion;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de integración: ensamblar → cargar → ejecutar en el {@link Controlador}.
 * Verifican que el ciclo completo fetch–decode–execute produce los efectos
 * esperados sobre registros, puertos, pila e interrupciones.
 */
class ControladorIntegracionTest {

    private Ensamblador ensamblador;
    private Controlador controlador;

    @BeforeEach
    void setUp() {
        ensamblador = new Ensamblador();
        controlador = new Controlador();
    }

    /** Ensambla, exige que sea correcto y lo carga en el Controlador. */
    private void cargar(String fuente) {
        ResultadoEnsamblaje r = ensamblador.ensamblar(fuente);
        assertTrue(r.esCorrecto(),
                "errores: " + (r.errores.isEmpty() ? "-" : r.errores.get(0)));
        controlador.cargarPrograma(r.palabras);
    }

    private int registro(int r) {
        return controlador.getAlmacenamiento().leerRegistro(r);
    }

    // --------------------------- Carga y reinicio -----------------------------

    @Test
    @DisplayName("cargarPrograma reinicia PC=0, SP=tope de SRAM y reloj en 0")
    void cargarReinicia() {
        cargar("NOP\nNOP\nRET");

        assertEquals(0, controlador.getPc());
        assertEquals(AlmacenamientoDatos.SP_INICIAL, controlador.getSp());
        assertEquals(0, controlador.getCiclos());
        assertFalse(controlador.isDetenido());
    }

    @Test
    @DisplayName("reiniciar limpia el logger y el estado de la CPU")
    void reiniciarLimpia() {
        cargar("LDI r16, 0x01");
        controlador.ejecutar(5);
        assertTrue(controlador.getLogger().tamano() > 0);

        controlador.reiniciar();
        assertEquals(0, controlador.getLogger().tamano());
        assertEquals(0, controlador.getPc());
        assertEquals(0, registro(16));
    }

    // ------------------------------- Pasos -----------------------------------

    @Test
    @DisplayName("paso() devuelve el detalle de cada instrucción ejecutada")
    void pasoAPaso() {
        cargar("LDI r16, 0x2A\nLDI r17, 0x05\nADD r16, r17");

        PasoEjecucion p1 = controlador.paso();
        assertNotNull(p1);
        assertEquals(0, p1.pc);
        assertEquals("LDI r16, 0x2A", p1.instruccion);
        assertFalse(p1.detenido);
        assertTrue(p1.registrosModificados.contains(16));

        PasoEjecucion p2 = controlador.paso();
        assertEquals(1, p2.pc);
        assertEquals(1, p2.ciclo, "cada instrucción vale 1 ciclo");

        PasoEjecucion p3 = controlador.paso();
        assertEquals(0x2A + 0x05, registro(16));
        assertEquals(2, p3.pc);
        assertTrue(p3.detalle.contains("C=0"));
    }

    @Test
    @DisplayName("ejecutar(maxPasos) se detiene al llegar al máximo")
    void ejecutarMaxPasos() {
        cargar("NOP\nNOP\nNOP\nNOP");

        List<PasoEjecucion> hechos = controlador.ejecutar(2);
        assertEquals(2, hechos.size());
        assertEquals(2, controlador.getPc());
        assertEquals(2, controlador.getCiclos());
    }

    @Test
    @DisplayName("Un bucle infinito se corta con el máximo de pasos")
    void bucleInfinito() {
        cargar("bucle:\n  NOP\n  RJMP bucle");

        List<PasoEjecucion> hechos = controlador.ejecutar(50);
        assertEquals(50, hechos.size());
        assertFalse(controlador.isDetenido());
        int pcFinal = controlador.getPc();
        assertTrue(pcFinal == 0 || pcFinal == 1,
                "termina dentro del bucle, PC=" + pcFinal);
    }

    // ------------------------------- ALU en contexto --------------------------

    @Test
    @DisplayName("CP + BREQ: salta cuando los registros son iguales")
    void comparaYSalta() {
        cargar("LDI r16, 0x10\n"
                + "LDI r17, 0x10\n"
                + "CP r16, r17\n"
                + "BREQ igual\n"
                + "LDI r18, 0x00\n"
                + "RJMP fin\n"
                + "igual:\n  LDI r18, 0x01\n"
                + "fin:\n  NOP");

        controlador.ejecutar(20);

        assertEquals(0x01, registro(18), "debió saltar a la etiqueta 'igual'");
        assertFalse(controlador.isDetenido());
    }

    @Test
    @DisplayName("CP + BRNE: no salta cuando los registros son distintos")
    void comparaNoSalta() {
        cargar("LDI r16, 0x10\n"
                + "LDI r17, 0x20\n"
                + "CP r16, r17\n"
                + "BRNE distinto\n"
                + "LDI r18, 0x00\n"
                + "RJMP fin\n"
                + "distinto:\n  LDI r18, 0xFF\n"
                + "fin:\n  NOP");

        controlador.ejecutar(20);

        assertEquals(0xFF, registro(18));
    }

    @Test
    @DisplayName("Un contador con DEC + BRNE recorre exactamente N iteraciones")
    void contadorConBucle() {
        cargar("LDI r16, 0x05\n"
                + "CLR r17\n"
                + "ciclo:\n  INC r17\n"
                + "  DEC r16\n"
                + "  BRNE ciclo\n"
                + "  NOP");

        controlador.ejecutar(60);

        assertEquals(0, registro(16), "r16 llegó a 0");
        assertEquals(5, registro(17), "r17 se incrementó 5 veces");
        assertTrue(controlador.getAlu().isZ());
    }

    @Test
    @DisplayName("La suma con acarreo encadenada funciona (ADC entre words)")
    void sumaConAcarreo() {
        cargar("LDI r16, 0xFF\n"
                + "LDI r17, 0x01\n"
                + "ADD r16, r17\n"          // 0xFF + 1 = 0x00, C=1
                + "LDI r18, 0x00\n"
                + "ADC r18, r19\n");         // 0 + 0 + C(1) = 1

        controlador.ejecutar(10);

        assertEquals(0x00, registro(16));
        assertEquals(0x01, registro(18), "el acarreo pasó al byte alto");
        assertFalse(controlador.getAlu().isC(),
                "el ADC consumió el acarreo (0 + 0 + 1 = 1, sin acarreo de salida)");
    }

    // ------------------------------ E/S con OUT/IN ----------------------------

    @Test
    @DisplayName("OUT escribe PORTB y lo refleja en el latch y en el pin")
    void outEscribePuerto() {
        cargar("LDI r16, 0b10101010\n"
                + "SBI DDRB, 0\n"        // PB0 como salida
                + "OUT PORTB, r16");

        controlador.ejecutar(10);

        PuertosEntradaSalida puertos = controlador.getPuertos();
        assertEquals(0b10101010, puertos.leerLatch(PuertosEntradaSalida.PUERTO_B));
        assertEquals(0, puertos.leerPin(PuertosEntradaSalida.PUERTO_B, 0));
        assertEquals(1, puertos.leerPin(PuertosEntradaSalida.PUERTO_B, 1));
        assertEquals(0b10101010,
                controlador.getAlmacenamiento().leerByte(PuertosEntradaSalida.DIR_PORTB));
    }

    @Test
    @DisplayName("IN lee PINB con la señal externa que llega del tablero")
    void inLeePin() {
        cargar("IN r16, PINB");

        controlador.getPuertos().escribirSenalExterna(
                PuertosEntradaSalida.PUERTO_B, 3, PuertosEntradaSalida.ALTO);
        controlador.ejecutar(5);

        assertEquals(0b0000_1000, registro(16), "r16 recibió el nivel de PB3");
    }

    @Test
    @DisplayName("SBIS salta la instrucción siguiente si el bit está en 1")
    void sbisSalta() {
        cargar("LDI r16, 0b0000_0100\n"
                + "SBRS r16, 2\n"         // bit 2 = 1 → salta
                + "LDI r17, 0xEE\n"       // se salta
                + "LDI r18, 0x11\n");     // se ejecuta

        controlador.ejecutar(10);

        assertEquals(0x00, registro(17), "la instrucción saltada no corrió");
        assertEquals(0x11, registro(18));
    }

    @Test
    @DisplayName("CBI/SBI modifican un bit de un registro de E/S")
    void cbiSbi() {
        cargar("SBI DDRB, 5\n"
                + "SBI DDRB, 2\n"
                + "CBI DDRB, 5");

        controlador.ejecutar(10);

        PuertosEntradaSalida puertos = controlador.getPuertos();
        assertTrue(puertos.esSalida(PuertosEntradaSalida.PUERTO_B, 5) == false,
                "CBI limpió PB5");
        assertTrue(puertos.esSalida(PuertosEntradaSalida.PUERTO_B, 2));
    }

    // -------------------------------- Pila -----------------------------------

    @Test
    @DisplayName("RCALL apila la dirección de retorno y RET la recupera")
    void rcallRet() {
        cargar("LDI r16, 0x01\n"
                + "RCALL subrutina\n"
                + "LDI r17, 0x02\n"
                + "RJMP fin\n"
                + "subrutina:\n  LDI r18, 0x03\n  RET\n"
                + "fin:\n  NOP");

        int spInicial = controlador.getSp();
        controlador.ejecutar(30);

        assertEquals(0x01, registro(16));
        assertEquals(0x03, registro(18), "la subrutina corrió");
        assertEquals(0x02, registro(17), "continuó después del CALL");
        assertEquals(spInicial, controlador.getSp(), "la pila quedó equilibrada");
    }

    @Test
    @DisplayName("PUSH/POP guardan y recuperan un registro")
    void pushPop() {
        cargar("LDI r16, 0x5A\n"
                + "PUSH r16\n"
                + "LDI r16, 0x00\n"
                + "POP r16");

        int spInicial = controlador.getSp();
        controlador.ejecutar(10);

        assertEquals(0x5A, registro(16), "POP recuperó el valor original");
        assertEquals(spInicial, controlador.getSp());
    }

    @Test
    @DisplayName("Un POP sin nada en la pila detiene el procesador (underflow)")
    void stackUnderflow() {
        cargar("POP r16");

        controlador.ejecutar(5);

        assertTrue(controlador.isDetenido(), "debió detectar el subflujo");
        assertTrue(controlador.getError().toLowerCase().contains("pila"),
                "error: " + controlador.getError());
    }

    @Test
    @DisplayName("Un programa que retorna sin haber llamado detiene la CPU")
    void retSinLlamada() {
        cargar("NOP\nRET");

        controlador.ejecutar(5);

        assertTrue(controlador.isDetenido());
    }

    // ---------------------------- Interrupciones ------------------------------

    @Test
    @DisplayName("SEI + flanco en PD2 apila el PC y salta al vector 1")
    void interrupcionInt0() {
        // El vector INT0 ocupa la palabra 1: el handler vive ahí (como en el AVR real)
        cargar("RJMP inicio\n"                 // palabra 0 (RESET)
                + ".org 1\n"
                + "handler: LDI r17, 0x77\n"   // palabra 1 (vector INT0)
                + "  RETI\n"                   // palabra 2
                + "inicio:\n"                  // palabra 3
                + "SEI\n"
                + "SBI EIMSK, 0\n"             // habilita INT0
                + "LDI r16, 0x01\n"
                + "bucle: RJMP bucle\n"
                + "fin: NOP");

        PuertosEntradaSalida puertos = controlador.getPuertos();
        controlador.getPuertos().escribirSenalExterna(
                PuertosEntradaSalida.PUERTO_D, 2, PuertosEntradaSalida.FLUTUANTE);

        // EICRA por defecto = 0 (nivel); configurar flanco de subida
        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_EICRA, 0x01);

        controlador.ejecutar(6);          // RJMP, SEI, SBI, LDI, y entra al bucle
        int pcAntes = controlador.getPc();
        assertEquals(6, pcAntes, "debe estar en el bucle");

        // Llega el flanco
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);

        List<PasoEjecucion> pasos = controlador.ejecutar(10);
        boolean vioInterrupcion = pasos.stream().anyMatch(p -> p.esInterrupcion);
        assertTrue(vioInterrupcion, "debió atenderse la interrupción");

        // El handler puso 0x77 en r17 y el RETI volvió al bucle
        assertEquals(0x77, registro(17), "el handler se ejecutó");
        assertEquals(6, controlador.getPc(), "RETI regresó al bucle");
        assertTrue(controlador.getAlu().isI(), "RETI re-habilitó las interrupciones");
    }

    @Test
    @DisplayName("Sin SEI la interrupción queda pendiente y no se atiende")
    void interrupcionDeshabilitada() {
        cargar("SBI EIMSK, 0\n"
                + "bucle: NOP\n  RJMP bucle\n"
                + "handler: LDI r17, 0x77\n  RETI");

        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_EICRA, 0x01);
        controlador.ejecutar(4);

        controlador.getPuertos().escribirSenalExterna(
                PuertosEntradaSalida.PUERTO_D, 2, PuertosEntradaSalida.ALTO);
        controlador.ejecutar(20);

        assertEquals(0x00, registro(17), "el handler NO debe correr con I=0");
        assertEquals(1, controlador.getPuertos().getEifr() & 1,
                "la bandera queda pendiente");
    }

    @Test
    @DisplayName("El desbordamiento del Timer0 genera su interrupción")
    void interrupcionTimer0() {
        // TIMSK0 (0x6E) está fuera del rango de IN/OUT: se accede con LDS/STS.
        // El vector Timer0 OVF es la palabra 8, así que el ISR va en .org 8.
        cargar("SEI\n"
                + "LDS r16, TIMSK0\n"       // 2 palabras
                + "ORI r16, 0x01\n"         // TOIE0 = 1
                + "STS TIMSK0, r16\n"       // 2 palabras
                + "bucle: RJMP bucle\n"
                + ".org 8\n"
                + "isr: INC r17\n"
                + "  RETI");

        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_TCCR0B, 0x01);   // prescalador 1

        controlador.ejecutar(8);           // deja la CPU en el bucle con TOIE0 activo

        // Armar el timer justo antes de desbordar
        controlador.getAlmacenamiento().escribirByte(
                PuertosEntradaSalida.DIR_TCNT0, 0xFF);

        List<PasoEjecucion> pasos = controlador.ejecutar(20);
        boolean vioInterrupcion = pasos.stream().anyMatch(p -> p.esInterrupcion);
        assertTrue(vioInterrupcion, "TOV0 debió generar la interrupción");
        assertTrue(registro(17) >= 1, "el ISR se ejecutó al menos una vez");
    }

    // --------------------------- ADC por programa -----------------------------

    @Test
    @DisplayName("Un programa lee el potenciómetro por ADMUX/ADCSRA")
    void lecturaAdc() {
        cargar("LDI r16, 0x03\n"           // canal 3
                + "STS ADMUX, r16\n"
                + "LDI r17, 0x40\n"         // ADSC = 1
                + "STS ADCSRA, r17\n"
                + "LDS r18, ADCL\n"
                + "LDS r19, ADCH");

        controlador.getPuertos().escribirSenalAnalogica(3, 600);
        controlador.ejecutar(20);

        assertEquals(600 & 0xFF, registro(18), "byte bajo de la conversión");
        assertEquals(600 >> 8, registro(19), "byte alto de la conversión");
    }

    // ------------------------------ Logger -----------------------------------

    @Test
    @DisplayName("El logger registra cada instrucción con su PC y detalle")
    void loggerRegistra() {
        cargar("LDI r16, 0x01\nLDI r17, 0x02");
        controlador.ejecutar(2);

        LoggerEjecucion log = controlador.getLogger();
        assertEquals(2, log.tamano());

        LoggerEjecucion.Entrada e1 = log.entradas().get(0);
        assertEquals(0, e1.pc);
        assertEquals("0xE001", e1.palabraHex, "LDI r16, 0x01 = 0xE001");
        assertTrue(e1.instruccion.startsWith("LDI"));
        assertTrue(e1.detalle.contains("r16"));

        assertTrue(log.ultima().detalle.contains("r17"));
        assertEquals(2, log.ultimas(2).size());
    }

    @Test
    @DisplayName("La línea de consola del logger es legible")
    void formatoLinea() {
        cargar("NOP");
        controlador.ejecutar(1);

        String linea = controlador.getLogger().ultima().aLinea();
        assertTrue(linea.contains("PC=0000"), linea);
        assertTrue(linea.contains("NOP"), linea);
    }

    // -------------------------- Errores controlados --------------------------

    @Test
    @DisplayName("Una instrucción no soportada detiene el procesador con mensaje")
    void instruccionNoSoportada() {
        // 0x9409 no corresponde a ninguna instrucción del subconjunto
        int[] malo = {0x9409};
        controlador.cargarPrograma(malo);
        controlador.ejecutar(5);

        assertTrue(controlador.isDetenido());
        assertTrue(controlador.getError().contains("no soportada"),
                "error: " + controlador.getError());
    }

    @Test
    @DisplayName("Un PC fuera de la Flash detiene el procesador")
    void pcFueraDeFlash() {
        cargar("RJMP -1");
        // k = -1 en la dirección 0 → destino 0, no sale. Usamos un salto lejano.
        controlador.cargarPrograma(new int[]{0xCFF0});   // RJMP a dirección negativa
        controlador.ejecutar(5);

        assertTrue(controlador.isDetenido());
    }

    @Test
    @DisplayName("resumen() describe el estado actual de la CPU")
    void resumen() {
        cargar("LDI r16, 0x01");
        controlador.ejecutar(1);

        String resumen = controlador.resumen();
        assertTrue(resumen.contains("PC"), resumen);
        assertTrue(resumen.contains("ciclos"), resumen);
    }

    @Test
    @DisplayName("opcodeDe() expone el opcode de una instrucción decodificada")
    void opcodeDe() {
        assertNotNull(Controlador.opcodeDe(simulador.cpu.Instruccion.de(
                simulador.cpu.OpCode.NOP)));
    }
}
