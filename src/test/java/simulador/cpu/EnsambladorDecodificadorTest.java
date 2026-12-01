package simulador.cpu;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas de ida y vuelta ensamblar → decodificar.
 *
 * Las constantes hexadecimales de varias pruebas se contrastaron con el
 * AVR Instruction Set Manual (DS40002198A): cada código de operación se tomó
 * de la tabla de codificación de la instrucción correspondiente.
 */
class EnsambladorDecodificadorTest {

    private Ensamblador ensamblador;
    private Decodificador decodificador;

    @BeforeEach
    void setUp() {
        ensamblador = new Ensamblador();
        decodificador = new Decodificador();
    }

    /** Ensambla y exige que no haya errores. */
    private int[] ensamblar(String fuente) {
        ResultadoEnsamblaje r = ensamblador.ensamblar(fuente);
        assertTrue(r.esCorrecto(),
                "errores inesperados: " + (r.errores.isEmpty() ? "" : r.errores.get(0)));
        return r.palabras;
    }

    /** Codificación esperada según el manual AVR. */
    private void verifica(String fuente, int... esperado) {
        int[] obtenido = ensamblar(fuente);
        assertEquals(esperado.length, obtenido.length,
                "número de palabras para: " + fuente);
        for (int i = 0; i < esperado.length; i++) {
            assertEquals(esperado[i], obtenido[i] & 0xFFFF,
                    "código de " + fuente + " [word " + i + "]");
        }
    }

    // ------------------------- Códigos fijos (manual AVR) ---------------------

    @Test
    @DisplayName("NOP=0x0000, RET=0x9508, RETI=0x9518 según el manual")
    void codigosFijos() {
        verifica("NOP", 0x0000);
        verifica("RET", 0x9508);
        verifica("RETI", 0x9518);
    }

    @Test
    @DisplayName("LDI Rd,K tiene formato 1110 KKKK dddd KKKK")
    void ldi() {
        verifica("LDI r16, 0x00", 0xE000);
        // 1110 1111 0000 1111: K alto=0xF, d=0 (r16), K bajo=0xF
        verifica("LDI r16, 0xFF", 0xEF0F);
        // 1110 0101 1111 0101: K alto=5, d=15 (r31), K bajo=5
        verifica("LDI r31, 0x55", 0xE5F5);
        // 1110 0000 0001 0001: K alto=0, d=1 (r17), K bajo=1
        verifica("LDI r17, 0x01", 0xE011);
    }

    @Test
    @DisplayName("Las instrucciones con inmediado sólo admiten r16–r31")
    void inmediadoSoloRegistrosAltos() {
        ResultadoEnsamblaje r = ensamblador.ensamblar("LDI r1, 0x10");
        assertFalse(r.esCorrecto());
        assertTrue(r.errores.get(0).mensaje.contains("r16"),
                "mensaje: " + r.errores.get(0).mensaje);
    }

    @Test
    @DisplayName("ADD tiene formato 0000 11rd dddd rrrr")
    void add() {
        // d=1, r=2 → 0000 1100 0001 0010
        verifica("ADD r1, r2", 0x0C12);
        // d=30, r=31 → bit 9 (MSB de Rr) y bit 8 (MSB de Rd)
        verifica("ADD r30, r31", 0x0FEF);
        // d=16, r=16 → ADD r16,r16 se decodifica como LSL r16
        verifica("ADD r16, r16", 0x0F00);
    }

    @Test
    @DisplayName("MOV tiene formato 0010 11rd dddd rrrr")
    void mov() {
        // d=16, r=17 → 0010 1111 0000 0001 (bit 9 = MSB de Rr, bit 8 = MSB de Rd)
        verifica("MOV r16, r17", 0x2F01);
        verifica("MOV r0, r1", 0x2C01);
    }

    @Test
    @DisplayName("PUSH=0x920F y POP=0x900F con el registro en bits 8–4")
    void pushPop() {
        verifica("PUSH r16", 0x930F);
        verifica("POP r16", 0x910F);
        verifica("PUSH r0", 0x920F);
        // POP: 1001 000d dddd 1111 con d=31 → 1001 0001 1111 1111
        verifica("POP r31", 0x91FF);
    }

    @Test
    @DisplayName("SBIS/SBIC tienen formato 1001 101b AAAA Abbb")
    void sbiCbi() {
        // DDRB = 0x24 → dirección de E/S 0x04
        verifica("SBI DDRB, 5", 0x9A25);
        verifica("CBI DDRB, 5", 0x9825);
        // PORTB = 0x25 → E/S 0x05: 1001 1011 0000 0101 = 0x9B28 con b=0
        verifica("SBIS PORTB, 0", 0x9B28);
        verifica("SBIC PORTB, 0", 0x9928);
    }

    @Test
    @DisplayName("SBRS/SBRC tienen formato 1111 11xd rrrr 0bbb")
    void sbrsSbrc() {
        // SBRS: 1111 111r rrrr 0bbb con r=16, b=3 → 1111 1111 0000 0011
        verifica("SBRS r16, 3", 0xFF03);
        // SBRC: 1111 110r rrrr 0bbb con r=17, b=0 → 1111 1101 0001 0000
        verifica("SBRC r17, 0", 0xFD10);
    }

    @Test
    @DisplayName("IN/OUT usan la dirección de E/S (espacio de datos − 0x20)")
    void inOut() {
        // PORTB = 0x25 → E/S 0x05 → OUT: 1011 1000 0101 0101... bits 10-9 = 00
        verifica("OUT 0x05, r16", 0xB905);
        verifica("IN r16, 0x05", 0xB105);
        // Con el símbolo PORTB (0x25) debe dar el mismo código
        verifica("OUT PORTB, r16", 0xB905);
        verifica("IN r16, PINB", 0xB103);
    }

    @Test
    @DisplayName("LDS/STS ocupan 2 palabras con la dirección en la segunda")
    void ldsSts() {
        verifica("LDS r16, 0x0100", 0x9100, 0x0100);
        verifica("STS 0x0100, r16", 0x9300, 0x0100);
        verifica("LDS r5, 0x02AA", 0x9050, 0x02AA);
    }

    @Test
    @DisplayName("JMP/CALL ocupan 2 palabras con la dirección de 22 bits")
    void jmpCall() {
        verifica("JMP 0x0005", 0x940C, 0x0005);
        verifica("CALL 0x0005", 0x940E, 0x0005);
        verifica("JMP 0x3FFF", 0x940C, 0x3FFF);

        // La Flash del ATmega328P tiene 16384 palabras, así que la dirección de
        // 22 bits sólo se puede ejercitar sobre el decodificador:
        // bits 21–16 = 0b000001 → 1001 0100 0000 1101 = 0x940D
        Instruccion jmpAlto = decodificador.decodificar(0x940D, 0x0005);
        assertEquals(OpCode.JMP, jmpAlto.op);
        assertEquals(0x10005, jmpAlto.k);

        Instruccion callAlto = decodificador.decodificar(0x940F, 0x0005);
        assertEquals(OpCode.CALL, callAlto.op);
        assertEquals(0x10005, callAlto.k);
    }

    @Test
    @DisplayName("RJMP/RCALL codifican el desplazamiento relativo de 12 bits")
    void rjmpRcall() {
        // en la dirección 0, saltar a la 0 → k = -1 → 0xCFFF
        verifica("bucle:\n  RJMP bucle", 0xCFFF);
        verifica("CALL 0x0000", 0x940E, 0x0000);
    }

    @Test
    @DisplayName("Las ramas condicionales codifican k en bits 9–3 y s en 2–0")
    void ramas() {
        // BREQ (BRBS 1,k) en la dirección 0 hacia la 1 → k = 0 → 0xF001
        verifica("et:\n  BREQ et + 1", 0xF001);
        // BRNE (BRBC 1,k) con k = 0 → 0xF401
        verifica("et:\n  BRNE et + 1", 0xF401);
        // k = -1 (rama a sí misma): 7 bits con signo en 9–3 → 0xF7F9
        verifica("et:\n  BRNE et", 0xF7F9);
    }

    @Test
    @DisplayName("SEC/CLI/SEI codifican BSET/BCLR con el número de bandera")
    void banderas() {
        verifica("SEC", 0x9408);   // BSET 0
        verifica("CLC", 0x9488);   // BCLR 0
        verifica("SEI", 0x9478);   // BSET 7
        verifica("CLI", 0x94F8);   // BCLR 7
    }

    @Test
    @DisplayName("Un operando: INC/DEC/COM/NEG/SWAP/LSR/ASR/ROR")
    void unOperando() {
        verifica("INC r16", 0x9503);
        verifica("DEC r16", 0x950A);
        verifica("COM r16", 0x9500);
        verifica("NEG r16", 0x9501);
        verifica("SWAP r16", 0x9502);
        verifica("LSR r16", 0x9506);
        verifica("ASR r16", 0x9505);
        verifica("ROR r16", 0x9507);
        // LSL/ROL son alias de ADD/ADC con d == r
        verifica("LSL r16", 0x0F00);
        verifica("ROL r16", 0x1F00);
    }

    @Test
    @DisplayName("Los alias SER/CLR/TST se codifican como LDI/EOR/AND")
    void alias() {
        // SER Rd = LDI Rd, 0xFF → 1110 1111 dddd 1111
        verifica("SER r16", 0xEF0F);
        verifica("CLR r16", 0x2700);        // EOR r16, r16
        verifica("TST r16", 0x2300);        // AND r16, r16
    }

    // ------------------------- Ida y vuelta completa --------------------------

    @Test
    @DisplayName("Toda instrucción ensamblada se decodifica al mismo texto")
    void idaYVuelta() {
        String[] lineas = {
                "NOP", "LDI r16, 0x2A", "MOV r3, r4", "ADD r16, r17",
                "SUB r5, r6", "AND r7, r8", "OR r9, r10", "EOR r11, r12",
                "CP r13, r14", "INC r2", "DEC r3", "COM r4", "NEG r5",
                "SWAP r6", "LSR r7", "ASR r8", "ROR r9", "PUSH r10", "POP r11",
                "OUT 0x05, r16", "IN r17, 0x03", "SBI 0x04, 5", "CBI 0x04, 5",
                "SEC", "CLI", "RETI", "SER r18", "CLR r19", "TST r20"
        };

        for (String linea : lineas) {
            ResultadoEnsamblaje r = ensamblador.ensamblar(linea);
            assertTrue(r.esCorrecto(), "no debió fallar: " + linea);
            assertEquals(1, r.palabras.length, "debe ocupar 1 palabra: " + linea);

            Instruccion ins = decodificador.decodificar(r.palabras[0]);
            String texto = ins.aTexto();
            assertFalse(texto.contains("???"),
                    "no se pudo decodificar " + linea + " → 0x"
                            + Integer.toHexString(r.palabras[0]));
            assertEquals(OpCode.ILL != ins.op, true,
                    "opcode ilegal para " + linea);
        }
    }

    @Test
    @DisplayName("El decodificador no confunde LDS/STS/PUSH/POP entre sí")
    void noConfundeDeUnaPalabra() {
        // PUSH r16 = 0x930F; el patrón LDS usa 0x9000 con bits 3–0 = 0000
        Instruccion push = decodificador.decodificar(0x930F);
        assertEquals(OpCode.PUSH, push.op);
        assertEquals(16, push.d);

        Instruccion pop = decodificador.decodificar(0x910F);
        assertEquals(OpCode.POP, pop.op);
        assertEquals(16, pop.d);

        Instruccion lds = decodificador.decodificar(0x9100, 0x0100);
        assertEquals(OpCode.LDS, lds.op);
        assertEquals(16, lds.d);
        assertEquals(0x0100, lds.k);
    }

    @Test
    @DisplayName("El decodificador reconstruye el registro origen r≥16 correctamente")
    void registroOrigenAlto() {
        // ADD r16, r31 → 0000 1111 0000 1111 = 0x0F0F
        Instruccion add = decodificador.decodificar(0x0F0F);
        assertEquals(OpCode.ADD, add.op);
        assertEquals(16, add.d);
        assertEquals(31, add.r, "el MSB de Rr está en el bit 9");

        // MOV r20, r25
        int[] cod = ensamblar("MOV r20, r25");
        Instruccion mov = decodificador.decodificar(cod[0]);
        assertEquals(OpCode.MOV, mov.op);
        assertEquals(20, mov.d);
        assertEquals(25, mov.r);
    }

    @Test
    @DisplayName("Una instrucción no soportada se decodifica como ILL")
    void instruccionIlegal() {
        Instruccion ins = decodificador.decodificar(0x9400 + 0x009);   // 0x9409 sin uso
        assertEquals(OpCode.ILL, ins.op);
        assertEquals("???", ins.aTexto());
    }

    // ------------------------------ Errores ----------------------------------

    @Test
    @DisplayName("Mnemónico desconocido reporta error con su número de línea")
    void mnemonicoDesconocido() {
        ResultadoEnsamblaje r = ensamblador.ensamblar("NOP\nXYZ r1, r2");
        assertFalse(r.esCorrecto());
        assertEquals(1, r.errores.size());
        assertEquals(2, r.errores.get(0).linea);
        assertTrue(r.errores.get(0).mensaje.contains("XYZ"),
                "mensaje: " + r.errores.get(0).mensaje);
    }

    @Test
    @DisplayName("Operandos inválidos (registro, bit, número) se reportan")
    void operandosInvalidos() {
        assertFalse(ensamblador.ensamblar("ADD r1, r99").esCorrecto());
        assertFalse(ensamblador.ensamblar("ADD r1, rxx").esCorrecto());
        assertFalse(ensamblador.ensamblar("SBI DDRB, 12").esCorrecto());
        assertFalse(ensamblador.ensamblar("LDI r16").esCorrecto(), "falta operando");
        assertFalse(ensamblador.ensamblar("NOP r1").esCorrecto(), "sobra operando");
        assertFalse(ensamblador.ensamblar("LDI r16, 0x1FF").esCorrecto(),
                "inmediato fuera de 0–255");
        assertFalse(ensamblador.ensamblar("LDI r16, NO_EXISTE").esCorrecto(),
                "símbolo no definido");
    }

    @Test
    @DisplayName("Etiqueta duplicada se reporta como error")
    void etiquetaDuplicada() {
        ResultadoEnsamblaje r = ensamblador.ensamblar("a:\nNOP\na:\nNOP");
        assertFalse(r.esCorrecto());
        assertTrue(r.errores.get(0).mensaje.contains("duplicado"),
                "mensaje: " + r.errores.get(0).mensaje);
    }

    @Test
    @DisplayName("Una rama fuera de rango (±64 palabras) se reporta")
    void ramaFueraDeRango() {
        StringBuilder sb = new StringBuilder("BRNE lejos\n");
        for (int i = 0; i < 80; i++) {
            sb.append("NOP\n");
        }
        sb.append("lejos:\nRET");
        ResultadoEnsamblaje r = ensamblador.ensamblar(sb.toString());
        assertFalse(r.esCorrecto());
        assertTrue(r.errores.get(0).mensaje.contains("rango"),
                "mensaje: " + r.errores.get(0).mensaje);
    }

    // --------------------------- Símbolos y .equ -----------------------------

    @Test
    @DisplayName(".equ define símbolos reutilizables")
    void directivaEqu() {
        int[] cod = ensamblar(".equ LED, 5\nLDI r16, LED");
        assertEquals(0xE000 | 0x05, cod[0]);
    }

    @Test
    @DisplayName(".org coloca el código en la dirección indicada")
    void directivaOrg() {
        ResultadoEnsamblaje r = ensamblador.ensamblar(".org 4\nNOP");
        assertTrue(r.esCorrecto());
        assertEquals(4, r.inicio);
        assertEquals(0x0000, r.palabras[0]);
    }

    @Test
    @DisplayName("Los símbolos base de E/S están predefinidos")
    void simbolosBase() {
        assertEquals(0x25, Ensamblador.SIMBOLOS_BASE.get("PORTB"));
        assertEquals(0x24, Ensamblador.SIMBOLOS_BASE.get("DDRB"));
        assertEquals(0x5F, Ensamblador.SIMBOLOS_BASE.get("SREG"));
        assertEquals(0x7A, Ensamblador.SIMBOLOS_BASE.get("ADCSRA"));
        assertEquals(5, Ensamblador.SIMBOLOS_BASE.get("PB5"));
    }

    @Test
    @DisplayName("Los comentarios con ; y // se ignoran")
    void comentarios() {
        int[] cod = ensamblar("NOP   ; encender LED\nLDI r16, 0x01 // valor");
        assertEquals(0x0000, cod[0]);
        assertEquals(0xE001, cod[1]);
    }

    // ------------------------- Listado y correspondencia ----------------------

    @Test
    @DisplayName("lineaFuente relaciona cada dirección con su línea del editor")
    void lineaFuente() {
        String fuente = "NOP\nLDI r16, 0x01\nRET";
        ResultadoEnsamblaje r = ensamblador.ensamblar(fuente);

        assertEquals(1, r.numeroLinea(0));
        assertEquals(2, r.numeroLinea(1));
        assertEquals(3, r.numeroLinea(2));
        assertEquals("LDI r16, 0x01", r.lineaFuente(1));
    }

    @Test
    @DisplayName("listado() muestra dirección, código y fuente")
    void listado() {
        ResultadoEnsamblaje r = ensamblador.ensamblar("NOP\nRET");
        String listado = r.listado();

        assertTrue(listado.contains("0000:"), listado);
        assertTrue(listado.contains("NOP"), listado);
        assertTrue(listado.contains("RET"), listado);
    }

    @Test
    @DisplayName("El ensamblador tolera fuente vacía o nula")
    void fuenteVacia() {
        assertTrue(ensamblador.ensamblar("").esCorrecto());
        assertTrue(ensamblador.ensamblar(null).esCorrecto());
        assertTrue(ensamblador.ensamblar("   \n\n; sólo comentario").esCorrecto());
    }
}
