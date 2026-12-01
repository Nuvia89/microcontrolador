package simulador.cpu;

import simulador.almacenamiento.AlmacenamientoDatos;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Ensamblador sencillo de dos pasadas: convierte texto ensamblador (subconjunto AVR)
 * en código máquina listo para cargar en la Flash.
 *
 * Pasada 1: recorre las líneas, define etiquetas y calcula el tamaño de cada
 *           instrucción (1 o 2 palabras) para conocer todas las direcciones.
 * Pasada 2: codifica cada instrucción ya con todos los símbolos resueltos.
 *
 * Sintaxis soportada:
 *   - comentarios con ";" o "//"
 *   - etiquetas "nombre:" (varias por línea)
 *   - directivas ".equ NOMBRE, expresión" y ".org dirección"
 *   - números decimales, 0x… hex, 0b… binario y 'c' de carácter
 *   - registros r0…r31 (el ensamblador no distingue mayúsculas)
 *   - símbolos de registros de E/S (PORTB, DDRB, PINB, ADCL, ADMUX, TCCR0B, …)
 *     escritos como dirección de espacio de datos; para IN/OUT/SBI se convierten
 *     automáticamente a dirección de E/S (valor − 0x20).
 */
public class Ensamblador {

    // ------------------------------ Símbolos base ------------------------------
    /** Direcciones de espacio de datos de los registros del ATmega328P. */
    public static final Map<String, Integer> SIMBOLOS_BASE = new HashMap<>();

    static {
        // Puertos de E/S (dirección de espacio de datos; IN/OUT resta 0x20)
        SIMBOLOS_BASE.put("PINB", 0x23);
        SIMBOLOS_BASE.put("DDRB", 0x24);
        SIMBOLOS_BASE.put("PORTB", 0x25);
        SIMBOLOS_BASE.put("PINC", 0x26);
        SIMBOLOS_BASE.put("DDRC", 0x27);
        SIMBOLOS_BASE.put("PORTC", 0x28);
        SIMBOLOS_BASE.put("PIND", 0x29);
        SIMBOLOS_BASE.put("DDRD", 0x2A);
        SIMBOLOS_BASE.put("PORTD", 0x2B);
        // Sistema
        SIMBOLOS_BASE.put("SPL", 0x5D);
        SIMBOLOS_BASE.put("SPH", 0x5E);
        SIMBOLOS_BASE.put("SREG", 0x5F);
        // Interrupciones
        SIMBOLOS_BASE.put("EIFR", 0x3C);
        SIMBOLOS_BASE.put("EIMSK", 0x3D);
        SIMBOLOS_BASE.put("EICRA", 0x69);
        SIMBOLOS_BASE.put("PCIFR", 0x3B);
        SIMBOLOS_BASE.put("PCICR", 0x68);
        // Timer0
        SIMBOLOS_BASE.put("GTCCR", 0x43);
        SIMBOLOS_BASE.put("TCCR0A", 0x44);
        SIMBOLOS_BASE.put("TCCR0B", 0x45);
        SIMBOLOS_BASE.put("TCNT0", 0x46);
        SIMBOLOS_BASE.put("OCR0A", 0x47);
        SIMBOLOS_BASE.put("OCR0B", 0x48);
        SIMBOLOS_BASE.put("TIFR0", 0x55);
        SIMBOLOS_BASE.put("TIMSK0", 0x6E);
        // ADC
        SIMBOLOS_BASE.put("ADCL", 0x78);
        SIMBOLOS_BASE.put("ADCH", 0x79);
        SIMBOLOS_BASE.put("ADCSRA", 0x7A);
        SIMBOLOS_BASE.put("ADCSRB", 0x7B);
        SIMBOLOS_BASE.put("ADMUX", 0x7C);
        SIMBOLOS_BASE.put("DIDR0", 0x7E);
        // Bits de puerto como constantes (SBI DDRB, PB5)
        for (int i = 0; i < 8; i++) {
            SIMBOLOS_BASE.put("PB" + i, i);
            SIMBOLOS_BASE.put("PC" + i, i);
            SIMBOLOS_BASE.put("PD" + i, i);
        }
    }

    // ------------------------- Alias de mnemónicos ----------------------------
    private static final class Traduccion {
        final OpCode op;
        final int operando;      // bit fijo (BRBS/BRBC/BSET/BCLR) o −1

        Traduccion(OpCode op, int operando) {
            this.op = op;
            this.operando = operando;
        }
    }

    private static final Map<String, Traduccion> TRADUCCIONES = new HashMap<>();

    static {
        // Ramas condicionales: alias de BRBS (bit puesto) / BRBC (bit limpio)
        rama("BRCS", OpCode.BRBS, 0);  rama("BRLO", OpCode.BRBS, 0);
        rama("BRCC", OpCode.BRBC, 0);  rama("BRSH", OpCode.BRBC, 0);
        rama("BREQ", OpCode.BRBS, 1);  rama("BRNE", OpCode.BRBC, 1);
        rama("BRMI", OpCode.BRBS, 2);  rama("BRPL", OpCode.BRBC, 2);
        rama("BRVS", OpCode.BRBS, 3);  rama("BRVC", OpCode.BRBC, 3);
        rama("BRLT", OpCode.BRBS, 4);  rama("BRGE", OpCode.BRBC, 4);
        rama("BRHS", OpCode.BRBS, 5);  rama("BRHC", OpCode.BRBC, 5);
        rama("BRTS", OpCode.BRBS, 6);  rama("BRTC", OpCode.BRBC, 6);
        rama("BRIE", OpCode.BRBS, 7);  rama("BRID", OpCode.BRBC, 7);
        // Banderas: alias de BSET / BCLR
        bandera("SEC", OpCode.BSET, 0);  bandera("CLC", OpCode.BCLR, 0);
        bandera("SEZ", OpCode.BSET, 1);  bandera("CLZ", OpCode.BCLR, 1);
        bandera("SEN", OpCode.BSET, 2);  bandera("CLN", OpCode.BCLR, 2);
        bandera("SEV", OpCode.BSET, 3);  bandera("CLV", OpCode.BCLR, 3);
        bandera("SEH", OpCode.BSET, 4);  bandera("CLH", OpCode.BCLR, 4);
        bandera("SES", OpCode.BSET, 5);  bandera("CLS", OpCode.BCLR, 5);
        bandera("SET", OpCode.BSET, 6);  bandera("CLT", OpCode.BCLR, 6);
        bandera("SEI", OpCode.BSET, 7);  bandera("CLI", OpCode.BCLR, 7);
    }

    private static void rama(String nombre, OpCode op, int s) {
        TRADUCCIONES.put(nombre, new Traduccion(op, s));
    }

    private static void bandera(String nombre, OpCode op, int s) {
        TRADUCCIONES.put(nombre, new Traduccion(op, s));
    }

    // --------------------------- Mnemónicos "extra" ---------------------------
    /** SER/CLR/TST son alias de otras instrucciones con un solo operando. */
    private static boolean esMnemonicoExtra(String mn) {
        return mn.equals("SER") || mn.equals("CLR") || mn.equals("TST");
    }

    private static boolean esConocido(String mn) {
        if (esMnemonicoExtra(mn) || TRADUCCIONES.containsKey(mn)) {
            return true;
        }
        for (OpCode op : OpCode.values()) {
            if (op != OpCode.ILL && op.name().equals(mn)) {
                return true;
            }
        }
        return false;
    }

    // --------------------------------- Errores --------------------------------
    private static final class Fallo extends Exception {
        Fallo(String mensaje) {
            super(mensaje);
        }
    }

    // ------------------------------- Elementos --------------------------------
    /** Instrucción registrada en la pasada 1, lista para codificarse en la 2. */
    private static final class Elemento {
        final int linea;
        final String mnemonico;
        final String textoOperandos;
        final String textoOriginal;
        final int pc;
        final OpCode op;
        final int operandoFijo;      // −1 si el operando va en el código

        Elemento(int linea, String mnemonico, String textoOperandos, String textoOriginal,
                 int pc, OpCode op, int operandoFijo) {
            this.linea = linea;
            this.mnemonico = mnemonico;
            this.textoOperandos = textoOperandos;
            this.textoOriginal = textoOriginal;
            this.pc = pc;
            this.op = op;
            this.operandoFijo = operandoFijo;
        }
    }

    // -------------------------------- Patrones --------------------------------
    private static final Pattern PATRON_ETIQUETA = Pattern.compile("^([A-Za-z_][A-Za-z0-9_]*):\\s*(.*)$");
    private static final Pattern PATRON_REGISTRO = Pattern.compile("^[rR](\\d{1,2})$");
    private static final Pattern PATRON_HEX = Pattern.compile("^0[xX]([0-9a-fA-F_]+)$");
    private static final Pattern PATRON_BIN = Pattern.compile("^0[bB]([01_]+)$");
    private static final Pattern PATRON_DEC = Pattern.compile("^-?[\\d_]+$");
    private static final Pattern PATRON_EQUIV = Pattern.compile("(?i)^\\.equ\\s+([A-Za-z_][A-Za-z0-9_]*)\\s*,\\s*(.+)$");
    private static final Pattern PATRON_ORG = Pattern.compile("(?i)^\\.org\\s+(.+)$");
    /** Expresión de dos términos con + o − (p. ej. "bucle + 2", "fin - inicio"). */
    private static final Pattern PATRON_EXPRESION =
            Pattern.compile("^(.+?)\\s*([+-])\\s*(.+)$");

    // =============================== ENSAMBLAR ================================
    public ResultadoEnsamblaje ensamblar(String fuente) {
        if (fuente == null) {
            fuente = "";
        }
        String[] lineas = fuente.split("\n", -1);
        List<ErrorEnsamblaje> errores = new ArrayList<>();
        Map<String, Integer> simbolos = new LinkedHashMap<>(SIMBOLOS_BASE);
        Map<Integer, Integer> lineaPorDireccion = new HashMap<>();
        List<Elemento> elementos = new ArrayList<>();

        int pc = 0;
        int maxDireccion = 0;

        // ------------------------------ Pasada 1 -------------------------------
        for (int i = 0; i < lineas.length; i++) {
            int numLinea = i + 1;
            String texto = quitarComentario(lineas[i]).trim();
            if (texto.isEmpty()) {
                continue;
            }

            // Etiquetas (puede haber varias en la misma línea)
            Matcher mEtiqueta;
            while ((mEtiqueta = PATRON_ETIQUETA.matcher(texto)).matches()) {
                String nombre = mEtiqueta.group(1).toUpperCase();
                if (simbolos.containsKey(nombre)) {
                    errores.add(new ErrorEnsamblaje(numLinea,
                            "Símbolo duplicado o reservado: " + mEtiqueta.group(1)));
                } else {
                    simbolos.put(nombre, pc);
                }
                texto = mEtiqueta.group(2).trim();
                if (texto.isEmpty()) {
                    break;
                }
            }
            if (texto.isEmpty()) {
                continue;
            }

            // Directivas
            Matcher mEqui = PATRON_EQUIV.matcher(texto);
            if (mEqui.matches()) {
                try {
                    int valor = evaluar(mEqui.group(2), simbolos);
                    simbolos.put(mEqui.group(1).toUpperCase(), valor);
                } catch (Fallo f) {
                    errores.add(new ErrorEnsamblaje(numLinea, f.getMessage()));
                }
                continue;
            }
            Matcher mOrg = PATRON_ORG.matcher(texto);
            if (mOrg.matches()) {
                try {
                    int destino = evaluar(mOrg.group(1), simbolos);
                    if (destino < 0 || destino > AlmacenamientoDatos.TAM_FLASH) {
                        throw new Fallo("Dirección .org fuera de la Flash: " + destino);
                    }
                    pc = destino;
                } catch (Fallo f) {
                    errores.add(new ErrorEnsamblaje(numLinea, f.getMessage()));
                }
                continue;
            }
            if (texto.startsWith(".")) {
                errores.add(new ErrorEnsamblaje(numLinea,
                        "Directiva desconocida: " + texto.split("\\s+")[0]));
                continue;
            }

            // Instrucción
            String[] partes = texto.split("\\s+", 2);
            String mn = partes[0].toUpperCase();
            String operandos = partes.length > 1 ? partes[1].trim() : "";

            if (!esConocido(mn)) {
                errores.add(new ErrorEnsamblaje(numLinea, "Mnemónico desconocido: " + partes[0]));
                continue;
            }

            OpCode op;
            int fijo = -1;
            if (TRADUCCIONES.containsKey(mn)) {
                Traduccion t = TRADUCCIONES.get(mn);
                op = t.op;
                fijo = t.operando;
            } else {
                op = opcodeDeMnemonico(mn);
            }

            Elemento e = new Elemento(numLinea, mn, operandos, texto.trim(), pc, op, fijo);
            elementos.add(e);
            pc += op.palabras();
            if (pc > maxDireccion) {
                maxDireccion = pc;
            }
        }

        // ------------------------------ Pasada 2 -------------------------------
        int[] palabras = new int[maxDireccion];
        for (Elemento e : elementos) {
            try {
                int[] cod = codificar(e, simbolos);
                if (e.pc + cod.length > palabras.length) {
                    throw new Fallo("El programa excede el espacio asignado");
                }
                for (int j = 0; j < cod.length; j++) {
                    palabras[e.pc + j] = cod[j] & 0xFFFF;
                    lineaPorDireccion.put(e.pc + j, e.linea);
                }
            } catch (Fallo f) {
                errores.add(new ErrorEnsamblaje(e.linea, f.getMessage()));
            }
        }

        // Dirección de la primera instrucción (según .org, o 0)
        int inicio = elementos.isEmpty() ? 0 : elementos.get(0).pc;
        return new ResultadoEnsamblaje(inicio, palabras, simbolos, errores,
                lineaPorDireccion, lineas);
    }

    /** SER/CLR/TST son alias: se codifican como LDI/EOR/AND respectivamente. */
    private static OpCode opcodeDeMnemonico(String mn) {
        switch (mn) {
            case "SER":
                return OpCode.LDI;
            case "CLR":
                return OpCode.EOR;
            case "TST":
                return OpCode.AND;
            default:
                return OpCode.valueOf(mn);
        }
    }

    // ============================== CODIFICACIÓN ==============================
    private int[] codificar(Elemento e, Map<String, Integer> simbolos) throws Fallo {
        String[] o = dividirOperandos(e.textoOperandos);
        OpCode op = e.op;

        // Alias que se traducen antes del despacho general
        if (e.mnemonico.equals("SER")) {            // SER Rd  ==  LDI Rd, 0xFF
            exigir(e, o, 1);
            int d = registro(o[0]);
            rango(d, 16, 31, "SER sólo admite r16–r31");
            return new int[]{0xE000 | (0xF0 << 4) | ((d - 16) << 4) | 0x0F};
        }
        if (e.mnemonico.equals("CLR")) {            // CLR Rd  ==  EOR Rd, Rd
            exigir(e, o, 1);
            int d = registro(o[0]);
            return new int[]{codRegistroRegistro(OpCode.EOR, d, d)};
        }
        if (e.mnemonico.equals("TST")) {            // TST Rd  ==  AND Rd, Rd
            exigir(e, o, 1);
            int d = registro(o[0]);
            return new int[]{codRegistroRegistro(OpCode.AND, d, d)};
        }

        switch (op) {
            case NOP:
            case RET:
            case RETI:
                exigir(e, o, 0);
                return new int[]{codFijo(op)};

            case LDI:
            case ANDI:
            case ORI:
            case SUBI:
            case CPI: {
                exigir(e, o, 2);
                int d = registro(o[0]);
                int k = evaluar(o[1], simbolos);
                rango(d, 16, 31, "Las instrucciones con inmediato sólo admiten r16–r31");
                rango(k, 0, 255, "El inmediato debe estar entre 0 y 255");
                return new int[]{codInmediato(op, d, k)};
            }

            case MOV:
            case ADD:
            case ADC:
            case SUB:
            case SBC:
            case AND:
            case OR:
            case EOR:
            case CP:
            case CPC: {
                exigir(e, o, 2);
                int d = registro(o[0]);
                int r = registro(o[1]);
                return new int[]{codRegistroRegistro(op, d, r)};
            }

            case INC:
            case DEC:
            case COM:
            case NEG:
            case SWAP:
            case LSL:
            case LSR:
            case ASR:
            case ROL:
            case ROR: {
                exigir(e, o, 1);
                int d = registro(o[0]);
                return new int[]{codUnOperando(op, d)};
            }

            case PUSH:
            case POP: {
                exigir(e, o, 1);
                int d = registro(o[0]);
                return new int[]{(op == OpCode.PUSH ? 0x920F : 0x900F) | (d << 4)};
            }

            case IN: {
                exigir(e, o, 2);
                int d = registro(o[0]);
                int a = dirEscribir(o[1], simbolos, 0x3F);
                return new int[]{0xB000 | ((a & 0x30) << 5) | (d << 4) | (a & 0x0F)};
            }

            case OUT: {
                exigir(e, o, 2);
                int r = registro(o[1]);
                int a = dirEscribir(o[0], simbolos, 0x3F);
                return new int[]{0xB800 | ((a & 0x30) << 5) | (r << 4) | (a & 0x0F)};
            }

            case SBI:
            case CBI:
            case SBIS:
            case SBIC: {
                exigir(e, o, 2);
                int a = dirEscribir(o[0], simbolos, 0x1F);
                int b = numeroBit(o[1]);
                int base = op == OpCode.SBI ? 0x9A00
                        : op == OpCode.CBI ? 0x9800
                        : op == OpCode.SBIS ? 0x9B00 : 0x9900;
                return new int[]{base | (a << 3) | b};
            }

            case SBRS:
            case SBRC: {
                exigir(e, o, 2);
                int r = registro(o[0]);
                int b = numeroBit(o[1]);
                return new int[]{(op == OpCode.SBRS ? 0xFE00 : 0xFC00) | (r << 4) | b};
            }

            case LDS: {
                exigir(e, o, 2);
                int d = registro(o[0]);
                int dir = dirDatos(o[1], simbolos);
                return new int[]{0x9000 | (d << 4), dir};
            }

            case STS: {
                exigir(e, o, 2);
                int r = registro(o[1]);
                int dir = dirDatos(o[0], simbolos);
                return new int[]{0x9200 | (r << 4), dir};
            }

            case JMP:
            case CALL: {
                exigir(e, o, 1);
                int dir = evaluar(o[0], simbolos);
                rango(dir, 0, AlmacenamientoDatos.TAM_FLASH - 1,
                        "La dirección debe estar dentro de la Flash (0–"
                                + (AlmacenamientoDatos.TAM_FLASH - 1) + " palabras)");
                int alto = (dir >> 16) & 0x3F;
                int primera = (op == OpCode.JMP ? 0x940C : 0x940E)
                        | ((alto >> 1) << 4) | (alto & 0x01);
                return new int[]{primera, dir & 0xFFFF};
            }

            case RJMP:
            case RCALL: {
                exigir(e, o, 1);
                int destino = evaluar(o[0], simbolos);
                int k = destino - (e.pc + 1);
                rango(k, -2048, 2047, "El salto relativo está fuera de rango (±2048 palabras)");
                return new int[]{(op == OpCode.RJMP ? 0xC000 : 0xD000) | (k & 0x0FFF)};
            }

            case BRBS:
            case BRBC: {
                int s;
                String etiqueta;
                if (e.operandoFijo >= 0) {          // alias (BRNE, BREQ, …)
                    exigir(e, o, 1);
                    s = e.operandoFijo;
                    etiqueta = o[0];
                } else {                            // forma general: BRBS s, etiqueta
                    exigir(e, o, 2);
                    s = evaluar(o[0], simbolos);
                    etiqueta = o[1];
                }
                rango(s, 0, 7, "El número de bandera debe estar entre 0 y 7");
                int destino = evaluar(etiqueta, simbolos);
                int k = destino - (e.pc + 1);
                rango(k, -64, 63, "La rama está fuera de rango (−64 a +63 palabras)");
                int base = op == OpCode.BRBS ? 0xF000 : 0xF400;
                return new int[]{base | ((k & 0x7F) << 3) | s};
            }

            case BSET:
            case BCLR: {
                int s;
                if (e.operandoFijo >= 0) {          // alias (SEC, SEI, CLI, …)
                    exigir(e, o, 0);
                    s = e.operandoFijo;
                } else {
                    exigir(e, o, 1);
                    s = evaluar(o[0], simbolos);
                }
                rango(s, 0, 7, "El número de bandera debe estar entre 0 y 7");
                int base = op == OpCode.BSET ? 0x9408 : 0x9488;
                return new int[]{base | (s << 4)};
            }

            default:
                throw new Fallo("Instrucción no soportada: " + e.mnemonico);
        }
    }

    // -------------------------------- Tablas ---------------------------------
    private static final Map<OpCode, Integer> BASE_REGISTRO = new HashMap<>();

    static {
        BASE_REGISTRO.put(OpCode.MOV, 0x2C00);
        BASE_REGISTRO.put(OpCode.ADD, 0x0C00);
        BASE_REGISTRO.put(OpCode.ADC, 0x1C00);
        BASE_REGISTRO.put(OpCode.SUB, 0x1800);
        BASE_REGISTRO.put(OpCode.SBC, 0x0800);
        BASE_REGISTRO.put(OpCode.AND, 0x2000);
        BASE_REGISTRO.put(OpCode.OR, 0x2800);
        BASE_REGISTRO.put(OpCode.EOR, 0x2400);
        BASE_REGISTRO.put(OpCode.CP, 0x1400);
        BASE_REGISTRO.put(OpCode.CPC, 0x0400);
    }

    private static final Map<OpCode, Integer> BASE_INMEDIATO = new HashMap<>();

    static {
        BASE_INMEDIATO.put(OpCode.LDI, 0xE000);
        BASE_INMEDIATO.put(OpCode.CPI, 0x3000);
        BASE_INMEDIATO.put(OpCode.ANDI, 0x7000);
        BASE_INMEDIATO.put(OpCode.ORI, 0x6000);
        BASE_INMEDIATO.put(OpCode.SUBI, 0x5000);
    }

    private static final Map<OpCode, Integer> BASE_UN_OPERANDO = new HashMap<>();

    static {
        BASE_UN_OPERANDO.put(OpCode.COM, 0x9400);
        BASE_UN_OPERANDO.put(OpCode.NEG, 0x9401);
        BASE_UN_OPERANDO.put(OpCode.SWAP, 0x9402);
        BASE_UN_OPERANDO.put(OpCode.INC, 0x9403);
        BASE_UN_OPERANDO.put(OpCode.ASR, 0x9405);
        BASE_UN_OPERANDO.put(OpCode.LSR, 0x9406);
        BASE_UN_OPERANDO.put(OpCode.ROR, 0x9407);
        BASE_UN_OPERANDO.put(OpCode.DEC, 0x940A);
    }

    private static int codFijo(OpCode op) {
        switch (op) {
            case NOP: return 0x0000;
            case RET: return 0x9508;
            case RETI: return 0x9518;
            default: throw new IllegalArgumentException("Sin código fijo para " + op);
        }
    }

    private static int codInmediato(OpCode op, int d, int k) {
        return BASE_INMEDIATO.get(op) | ((k & 0xF0) << 4) | ((d - 16) << 4) | (k & 0x0F);
    }

    /** Formato AVR "0000 11rd dddd rrrr": Rr MSB en el bit 9, Rd MSB en el bit 8. */
    private static int codRegistroRegistro(OpCode op, int d, int r) {
        return BASE_REGISTRO.get(op) | (d << 4) | (r & 0x0F) | ((r & 0x10) << 5);
    }

    private static int codUnOperando(OpCode op, int d) {
        switch (op) {
            case LSL:   // LSL Rd == ADD Rd, Rd
                return codRegistroRegistro(OpCode.ADD, d, d);
            case ROL:   // ROL Rd == ADC Rd, Rd
                return codRegistroRegistro(OpCode.ADC, d, d);
            default:
                return BASE_UN_OPERANDO.get(op) | (d << 4);
        }
    }

    // ============================== PARSING ==================================
    private static String quitarComentario(String linea) {
        int pos = linea.indexOf(';');
        int pos2 = linea.indexOf("//");
        int corte = -1;
        if (pos >= 0 && pos2 >= 0) {
            corte = Math.min(pos, pos2);
        } else if (pos >= 0) {
            corte = pos;
        } else if (pos2 >= 0) {
            corte = pos2;
        }
        return corte >= 0 ? linea.substring(0, corte) : linea;
    }

    private static String[] dividirOperandos(String texto) {
        if (texto == null || texto.trim().isEmpty()) {
            return new String[0];
        }
        String[] partes = texto.split(",");
        for (int i = 0; i < partes.length; i++) {
            partes[i] = partes[i].trim();
        }
        return partes;
    }

    private static void exigir(Elemento e, String[] operandos, int cantidad) throws Fallo {
        if (operandos.length != cantidad) {
            throw new Fallo("'" + e.mnemonico + "' espera " + cantidad
                    + (cantidad == 1 ? " operando" : " operandos")
                    + ", recibió " + operandos.length);
        }
    }

    private static int registro(String texto) throws Fallo {
        Matcher m = PATRON_REGISTRO.matcher(texto.trim());
        if (!m.matches()) {
            throw new Fallo("Se esperaba un registro (r0–r31): '" + texto + "'");
        }
        int r = Integer.parseInt(m.group(1));
        if (r > 31) {
            throw new Fallo("Registro fuera de rango: '" + texto + "' (máximo r31)");
        }
        return r;
    }

    private static int numeroBit(String texto) throws Fallo {
        int b;
        try {
            b = Integer.parseInt(texto.trim());
        } catch (NumberFormatException ex) {
            throw new Fallo("Se esperaba un número de bit (0–7): '" + texto + "'");
        }
        if (b < 0 || b > 7) {
            throw new Fallo("Número de bit fuera de rango: " + b + " (0–7)");
        }
        return b;
    }

    /** Evalúa un valor numérico o símbolo (decimal, 0x, 0b, 'c' o nombre). */
    private static int evaluar(String texto, Map<String, Integer> simbolos) throws Fallo {
        String t = texto.trim();
        if (t.isEmpty()) {
            throw new Fallo("Falta un valor");
        }

        // Expresión simple de dos términos: "etiqueta + 3", "fin - bucle", ...
        Matcher mExpr = PATRON_EXPRESION.matcher(t);
        if (mExpr.matches()) {
            int izq = evaluar(mExpr.group(1), simbolos);
            int der = evaluar(mExpr.group(3), simbolos);
            return mExpr.group(2).equals("+") ? izq + der : izq - der;
        }

        if (t.length() >= 3 && t.charAt(0) == '\'' && t.charAt(t.length() - 1) == '\'') {
            return t.charAt(1);
        }
        Matcher mHex = PATRON_HEX.matcher(t);
        if (mHex.matches()) {
            return (int) Long.parseLong(mHex.group(1).replace("_", ""), 16);
        }
        Matcher mBin = PATRON_BIN.matcher(t);
        if (mBin.matches()) {
            return (int) Long.parseLong(mBin.group(1).replace("_", ""), 2);
        }
        if (PATRON_DEC.matcher(t).matches()) {
            return Integer.parseInt(t.replace("_", ""));
        }
        Integer simbolo = simbolos.get(t.toUpperCase());
        if (simbolo == null) {
            throw new Fallo("Símbolo no definido: '" + t + "'");
        }
        return simbolo;
    }

    /**
     * Dirección para IN/OUT/SBI/CBI: si el valor es menor que 0x20 se toma como
     * dirección de E/S; si está entre 0x20 y el máximo se trata como dirección de
     * espacio de datos y se le resta 0x20 (los símbolos del ensamblador están en
     * espacio de datos, p. ej. PORTB = 0x25 → E/S 0x05).
     */
    private static int dirEscribir(String texto, Map<String, Integer> simbolos, int maximo)
            throws Fallo {
        int v = evaluar(texto, simbolos);
        if (v < 0) {
            throw new Fallo("Dirección de E/S inválida: " + v);
        }
        if (v < 0x20) {
            if (v > maximo) {
                throw new Fallo("Dirección de E/S fuera de rango: " + v + " (máximo " + maximo + ")");
            }
            return v;
        }
        int io = v - 0x20;
        if (io > maximo) {
            throw new Fallo("La dirección " + simulador.util.Hex.a(v, 2)
                    + " queda fuera del rango accesible con IN/OUT/SBI/CBI");
        }
        return io;
    }

    private static int dirDatos(String texto, Map<String, Integer> simbolos) throws Fallo {
        int v = evaluar(texto, simbolos);
        rango(v, 0, AlmacenamientoDatos.TAM_DATOS - 1,
                "Dirección fuera del espacio de datos (0–0x"
                        + Integer.toHexString(AlmacenamientoDatos.TAM_DATOS - 1) + ")");
        return v;
    }

    private static void rango(int valor, int min, int max, String mensaje) throws Fallo {
        if (valor < min || valor > max) {
            throw new Fallo(mensaje + ": " + valor);
        }
    }
}
