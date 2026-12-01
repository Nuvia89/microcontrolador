package simulador.cpu;

/**
 * Conjunto de instrucciones soportadas por el simulador (subconjunto del set AVR
 * del ATmega328P). El decodificador, el ensamblador y el Controlador comparten
 * este enumerado, de modo que el código máquina y el texto ensamblador siempre
 * coinciden.
 */
public enum OpCode {

    // De transferencia e inmediatos
    NOP, LDI, MOV, ANDI, ORI, SUBI, CPI,
    LDS, STS, PUSH, POP, IN, OUT,

    // Aritmético-lógicas (registro con registro)
    ADD, ADC, SUB, SBC, AND, OR, EOR, CP, CPC,

    // Un solo operando
    INC, DEC, COM, NEG, SWAP, LSL, LSR, ASR, ROL, ROR,

    // Manipulación de bits en registros y en E/S
    SBI, CBI, SBIS, SBIC, SBRS, SBRC,

    // Saltos y control
    RJMP, RCALL, JMP, CALL, RET, RETI, BSET, BCLR, BRBS, BRBC,

    /** Instrucción no reconocida o no soportada: detiene el Controlador. */
    ILL;

    /** Número de palabras de 16 bits que ocupa la instrucción en la Flash. */
    public int palabras() {
        switch (this) {
            case LDS:
            case STS:
            case JMP:
            case CALL:
                return 2;
            default:
                return 1;
        }
    }
}
