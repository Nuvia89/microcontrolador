package simulador.cpu;

/**
 * Decodificador: convierte una palabra de 16 bits de la Flash en una
 * {@link Instruccion} (ciclo <em>decode</em> del fetch-decode-execute).
 *
 * Sólo necesita la segunda palabra cuando la instrucción ocupa 2 palabras
 * (LDS, STS, JMP y CALL), que es el caso en el que se pasa el valor real de
 * palabraSiguiente; para el resto se ignora.
 *
 * Los patrones de bits siguen la codificación oficial del set AVR
 * (AVR Instruction Set Manual, DS40002198A).
 */
public class Decodificador {

    /** Decodifica la palabra en la dirección indicada. */
    public Instruccion decodificar(int palabra, int palabraSiguiente) {
        int p = palabra & 0xFFFF;

        // ---------------------- Operaciones de 2 palabras ----------------------
        if ((p & 0xFE0F) == 0x9000) {                       // LDS Rd, k
            return new Instruccion(OpCode.LDS, (p >> 4) & 0x1F, 0, palabraSiguiente & 0xFFFF, 0);
        }
        if ((p & 0xFE0F) == 0x9200) {                       // STS k, Rr
            return new Instruccion(OpCode.STS, 0, (p >> 4) & 0x1F, palabraSiguiente & 0xFFFF, 0);
        }
        if ((p & 0xFE0E) == 0x940C) {                       // JMP k (22 bits)
            int alto = ((((p >> 4) & 0x1F) << 1) | (p & 0x01)) << 16;
            return new Instruccion(OpCode.JMP, 0, 0, alto | (palabraSiguiente & 0xFFFF), 0);
        }
        if ((p & 0xFE0E) == 0x940E) {                       // CALL k (22 bits)
            int alto = ((((p >> 4) & 0x1F) << 1) | (p & 0x01)) << 16;
            return new Instruccion(OpCode.CALL, 0, 0, alto | (palabraSiguiente & 0xFFFF), 0);
        }

        // ------------------------------ Aritméticas ----------------------------
        // Formato AVR "0000 11rd dddd rrrr": el bit 9 es el MSB de Rr, el bit 8 es
        // el MSB de Rd, bits 7-4 = Rd3..0 y bits 3-0 = Rr3..0.
        if ((p & 0xFC00) == 0x0C00) {                       // ADD (LSL si d == r)
            int d = (p >> 4) & 0x1F, r = registroOrigen(p);
            return new Instruccion(d == r ? OpCode.LSL : OpCode.ADD, d, r, 0, 0);
        }
        if ((p & 0xFC00) == 0x1C00) {                       // ADC (ROL si d == r)
            int d = (p >> 4) & 0x1F, r = registroOrigen(p);
            return new Instruccion(d == r ? OpCode.ROL : OpCode.ADC, d, r, 0, 0);
        }
        if ((p & 0xFC00) == 0x1800) {                       // SUB
            return new Instruccion(OpCode.SUB, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x0800) {                       // SBC
            return new Instruccion(OpCode.SBC, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x2000) {                       // AND
            return new Instruccion(OpCode.AND, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x2800) {                       // OR
            return new Instruccion(OpCode.OR, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x2400) {                       // EOR
            return new Instruccion(OpCode.EOR, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x1400) {                       // CP
            return new Instruccion(OpCode.CP, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xFC00) == 0x0400) {                       // CPC
            return new Instruccion(OpCode.CPC, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }
        if ((p & 0xF000) == 0x3000) {                       // CPI Rd, K
            return new Instruccion(OpCode.CPI, 16 + ((p >> 4) & 0x0F), 0,
                    ((p >> 4) & 0xF0) | (p & 0x0F), 0);
        }
        if ((p & 0xF000) == 0xE000) {                       // LDI Rd, K
            return new Instruccion(OpCode.LDI, 16 + ((p >> 4) & 0x0F), 0,
                    ((p >> 4) & 0xF0) | (p & 0x0F), 0);
        }
        if ((p & 0xF000) == 0x7000) {                       // ANDI Rd, K
            return new Instruccion(OpCode.ANDI, 16 + ((p >> 4) & 0x0F), 0,
                    ((p >> 4) & 0xF0) | (p & 0x0F), 0);
        }
        if ((p & 0xF000) == 0x6000) {                       // ORI Rd, K
            return new Instruccion(OpCode.ORI, 16 + ((p >> 4) & 0x0F), 0,
                    ((p >> 4) & 0xF0) | (p & 0x0F), 0);
        }
        if ((p & 0xF000) == 0x5000) {                       // SUBI Rd, K
            return new Instruccion(OpCode.SUBI, 16 + ((p >> 4) & 0x0F), 0,
                    ((p >> 4) & 0xF0) | (p & 0x0F), 0);
        }
        if ((p & 0xFC00) == 0x2C00) {                       // MOV Rd, Rr
            return new Instruccion(OpCode.MOV, (p >> 4) & 0x1F, registroOrigen(p), 0, 0);
        }

        // --------------------------- Un solo operando --------------------------
        // Formato "1001 010d dddd 0000": el bit 8 es el MSB de Rd (d4), por lo
        // que la máscara es 0xFE00 y no 0xFF00 (si no, r16–r31 se leerían mal).
        if ((p & 0xFE00) == 0x9400) {
            int d = (p >> 4) & 0x1F;
            switch (p & 0x0F) {
                case 0x0: return new Instruccion(OpCode.COM, d, 0, 0, 0);
                case 0x1: return new Instruccion(OpCode.NEG, d, 0, 0, 0);
                case 0x2: return new Instruccion(OpCode.SWAP, d, 0, 0, 0);
                case 0x3: return new Instruccion(OpCode.INC, d, 0, 0, 0);
                case 0x5: return new Instruccion(OpCode.ASR, d, 0, 0, 0);
                case 0x6: return new Instruccion(OpCode.LSR, d, 0, 0, 0);
                case 0x7: return new Instruccion(OpCode.ROR, d, 0, 0, 0);
                case 0xA: return new Instruccion(OpCode.DEC, d, 0, 0, 0);
                default: break;                            // BSET/BCLR/RET/RETI/JMP/CALL
            }
        }
        if ((p & 0xFF0F) == 0x9408) {                       // BSET s / BCLR s
            boolean set = (p & 0x0080) == 0;
            int s = (p >> 4) & 0x07;
            return new Instruccion(set ? OpCode.BSET : OpCode.BCLR, s, 0, 0, 0);
        }
        if (p == 0x9508) {                                  // RET
            return Instruccion.de(OpCode.RET);
        }
        if (p == 0x9518) {                                  // RETI
            return Instruccion.de(OpCode.RETI);
        }
        if ((p & 0xFE0F) == 0x920F) {                       // PUSH Rd
            return new Instruccion(OpCode.PUSH, (p >> 4) & 0x1F, 0, 0, 0);
        }
        if ((p & 0xFE0F) == 0x900F) {                       // POP Rd
            return new Instruccion(OpCode.POP, (p >> 4) & 0x1F, 0, 0, 0);
        }

        // ----------------------- Manipulación de bits -------------------------
        if ((p & 0xFF00) == 0x9800) {                       // CBI A, b
            return new Instruccion(OpCode.CBI, 0, 0, (p >> 3) & 0x1F, p & 0x07);
        }
        if ((p & 0xFF00) == 0x9900) {                       // SBIC A, b
            return new Instruccion(OpCode.SBIC, 0, 0, (p >> 3) & 0x1F, p & 0x07);
        }
        if ((p & 0xFF00) == 0x9A00) {                       // SBI A, b
            return new Instruccion(OpCode.SBI, 0, 0, (p >> 3) & 0x1F, p & 0x07);
        }
        if ((p & 0xFF00) == 0x9B00) {                       // SBIS A, b
            return new Instruccion(OpCode.SBIS, 0, 0, (p >> 3) & 0x1F, p & 0x07);
        }
        if ((p & 0xFE00) == 0xFE00) {                       // SBRS Rr, b
            return new Instruccion(OpCode.SBRS, 0, (p >> 4) & 0x1F, 0, p & 0x07);
        }
        if ((p & 0xFE00) == 0xFC00) {                       // SBRC Rr, b
            return new Instruccion(OpCode.SBRC, 0, (p >> 4) & 0x1F, 0, p & 0x07);
        }

        // ------------------------ E/S y transferencias ------------------------
        if ((p & 0xF800) == 0xB000) {                       // IN Rd, A
            int a = ((p >> 5) & 0x30) | (p & 0x0F);
            return new Instruccion(OpCode.IN, (p >> 4) & 0x1F, 0, a, 0);
        }
        if ((p & 0xF800) == 0xB800) {                       // OUT A, Rr
            int a = ((p >> 5) & 0x30) | (p & 0x0F);
            return new Instruccion(OpCode.OUT, 0, (p >> 4) & 0x1F, a, 0);
        }

        // -------------------------------- Saltos --------------------------------
        if ((p & 0xF000) == 0xC000) {                       // RJMP k
            return new Instruccion(OpCode.RJMP, 0, 0, signo12(p & 0x0FFF), 0);
        }
        if ((p & 0xF000) == 0xD000) {                       // RCALL k
            return new Instruccion(OpCode.RCALL, 0, 0, signo12(p & 0x0FFF), 0);
        }
        if ((p & 0xF800) == 0xF000) {                       // BRBS / BRBC
            boolean siEstaPuesta = (p & 0x0400) == 0;
            int s = p & 0x07;
            int k = signo7((p >> 3) & 0x7F);
            return new Instruccion(siEstaPuesta ? OpCode.BRBS : OpCode.BRBC, s, 0, k, 0);
        }

        if (p == 0x0000) {                                  // NOP
            return Instruccion.de(OpCode.NOP);
        }

        return Instruccion.de(OpCode.ILL);                  // no soportada
    }

    /** Decodifica sólo con la propia palabra (instrucciones de 1 palabra). */
    public Instruccion decodificar(int palabra) {
        return decodificar(palabra, 0);
    }

    private static int signo12(int v) {
        return (v & 0x0800) != 0 ? v - 0x1000 : v;
    }

    /**
     * Registro origen de las instrucciones con formato "0000 11rd dddd rrrr":
     * el bit 9 es el MSB de Rr (bit 4) y los bits 3–0 son Rr3..0.
     */
    private static int registroOrigen(int p) {
        return (((p >> 9) & 0x01) << 4) | (p & 0x0F);
    }

    private static int signo7(int v) {
        return (v & 0x40) != 0 ? v - 0x80 : v;
    }
}
