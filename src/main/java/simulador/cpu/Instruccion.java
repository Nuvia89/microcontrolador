package simulador.cpu;

import simulador.util.Hex;

/**
 * Una instrucción decodificada: opcode más sus operandos.
 *
 * Campos:
 *  - d : registro destino (o número de bit 's' en BRBS/BRBC/BSET/BCLR)
 *  - r : registro origen
 *  - k : inmediato, dirección (JMP/CALL/LDS/STS) o desplazamiento en palabras
 *        (RJMP/RCALL y las ramas condicionales)
 *  - b : bit a manipular (SBI/CBI/SBIS/SBIC/SBRS/SBRC)
 */
public final class Instruccion {

    /** Alias de mnemónicos que el ensamblador acepta y cómo se traducen. */
    public static final class Alias {
        public final OpCode op;
        public final int operando;   // número de bit para BRBS/BRBC/BSET/BCLR, o −1

        Alias(OpCode op, int operando) {
            this.op = op;
            this.operando = operando;
        }
    }

    public final OpCode op;
    public final int d;
    public final int r;
    public final int k;
    public final int b;

    public Instruccion(OpCode op, int d, int r, int k, int b) {
        this.op = op;
        this.d = d;
        this.r = r;
        this.k = k;
        this.b = b;
    }

    public static Instruccion de(OpCode op) {
        return new Instruccion(op, 0, 0, 0, 0);
    }

    public static Instruccion conD(OpCode op, int d) {
        return new Instruccion(op, d, 0, 0, 0);
    }

    public static Instruccion conDR(OpCode op, int d, int r) {
        return new Instruccion(op, d, r, 0, 0);
    }

    public static Instruccion conK(OpCode op, int k) {
        return new Instruccion(op, 0, 0, k, 0);
    }

    public static Instruccion conB(OpCode op, int k, int b) {
        return new Instruccion(op, 0, 0, k, b);
    }

    /** Número de palabras que ocupa en la Flash. */
    public int palabras() {
        return op.palabras();
    }

    /**
     * Texto ensamblador de la instrucción (sin dirección).
     * Para las ramas condicionales muestra el alias legible (BRNE, BREQ, …).
     */
    public String aTexto() {
        switch (op) {
            case NOP:
                return "NOP";
            case RET:
                return "RET";
            case RETI:
                return "RETI";
            case LDI:
            case ANDI:
            case ORI:
            case SUBI:
            case CPI:
                return op.name() + " r" + d + ", " + Hex.a(k, 2);
            case MOV:
            case ADD:
            case ADC:
            case SUB:
            case SBC:
            case AND:
            case OR:
            case EOR:
            case CP:
            case CPC:
                return op.name() + " r" + d + ", r" + r;
            case INC:
            case DEC:
            case COM:
            case NEG:
            case SWAP:
            case LSL:
            case LSR:
            case ASR:
            case ROL:
            case ROR:
            case PUSH:
            case POP:
                return op.name() + " r" + d;
            case IN:
                return "IN r" + d + ", " + Hex.a(k, 2);
            case OUT:
                return "OUT " + Hex.a(k, 2) + ", r" + r;
            case SBI:
            case CBI:
            case SBIS:
            case SBIC:
                return op.name() + " " + Hex.a(k, 2) + ", " + b;
            case SBRS:
            case SBRC:
                return op.name() + " r" + r + ", " + b;
            case RJMP:
            case RCALL:
                return op.name() + " " + (k >= 0 ? "+" + k : String.valueOf(k));
            case JMP:
            case CALL:
                return op.name() + " " + Hex.a(k, 4);
            case LDS:
                return "LDS r" + d + ", " + Hex.a(k, 4);
            case STS:
                return "STS " + Hex.a(k, 4) + ", r" + r;
            case BSET:
                return Instruccion.aliasBanderas(true, d);
            case BCLR:
                return Instruccion.aliasBanderas(false, d);
            case BRBS:
                return aliasRama(true, d) + " " + (k >= 0 ? "+" + k : String.valueOf(k));
            case BRBC:
                return aliasRama(false, d) + " " + (k >= 0 ? "+" + k : String.valueOf(k));
            default:
                return "???";
        }
    }

    /**
     * Texto con la dirección de destino absoluta (para la consola y la evidencia).
     * @param pc dirección de palabra de esta instrucción
     */
    public String aTexto(int pc) {
        if (op == OpCode.BRBS || op == OpCode.BRBC) {
            int destino = pc + 1 + k;
            return aliasRama(op == OpCode.BRBS, d) + " " + Hex.a(destino, 4);
        }
        if (op == OpCode.RJMP || op == OpCode.RCALL) {
            int destino = pc + 1 + k;
            return op.name() + " " + Hex.a(destino, 4);
        }
        return aTexto();
    }

    /** Alias legible de una rama condicional según la bandera que prueba. */
    public static String aliasRama(boolean siEstaPuesta, int s) {
        switch (s) {
            case 0: return siEstaPuesta ? "BRCS" : "BRCC";
            case 1: return siEstaPuesta ? "BREQ" : "BRNE";
            case 2: return siEstaPuesta ? "BRMI" : "BRPL";
            case 3: return siEstaPuesta ? "BRVS" : "BRVC";
            case 4: return siEstaPuesta ? "BRLT" : "BRGE";
            case 5: return siEstaPuesta ? "BRHS" : "BRHC";
            case 6: return siEstaPuesta ? "BRTS" : "BRTC";
            default: return siEstaPuesta ? "BRIE" : "BRID";
        }
    }

    /** Alias legible de BSET/BCLR (SEC, SEI, CLI, …). */
    public static String aliasBanderas(boolean set, int s) {
        if (set) {
            return new String[]{"SEC", "SEZ", "SEN", "SEV", "SEH", "SES", "SET", "SEI"}[s];
        }
        return new String[]{"CLC", "CLZ", "CLN", "CLV", "CLH", "CLS", "CLT", "CLI"}[s];
    }

    @Override
    public String toString() {
        return aTexto();
    }
}
