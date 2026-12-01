package simulador.procesamiento;

/**
 * Procesamiento de señales: unidad aritmético-lógica (ALU) + banderas + acondicionamiento.
 *
 * Esta clase implementa las operaciones del set AVR sobre operandos de 8 bits y
 * actualiza las banderas del registro de estado (SREG):
 *
 *   C (bit 0) acarreo / préstamo sin signo
 *   Z (bit 1) resultado igual a cero
 *   N (bit 2) bit más significativo del resultado (signo)
 *   V (bit 3) desbordamiento en complemento a dos (signo)
 *   H (bit 4) acarreo desde el bit 3 (medio acarreo)
 *   S (bit 5) N xor V (signo para comparaciones con signo)
 *   T (bit 6) bit de transferencia (no usado en este simulador)
 *   I (bit 7) interrupciones habilitadas (lo maneja el Controlador)
 *
 * Además ofrece el acondicionamiento simple de señales que pide la práctica:
 * umbral, promedio, promedio móvil y antirrebote (los filtros con estado están como
 * clases internas estáticas).
 */
public class ProcesamientoSenales {

    // -------------------------------- Banderas --------------------------------
    public static final int BIT_C = 0;
    public static final int BIT_Z = 1;
    public static final int BIT_N = 2;
    public static final int BIT_V = 3;
    public static final int BIT_H = 4;
    public static final int BIT_S = 5;
    public static final int BIT_T = 6;
    public static final int BIT_I = 7;

    private int sreg;

    public ProcesamientoSenales() {
        reiniciar();
    }

    /** Reinicio del procesador: todas las banderas en 0 (incluye I). */
    public void reiniciar() {
        sreg = 0x00;
    }

    public int getSreg() {
        return sreg & 0xFF;
    }

    public void setSreg(int valor) {
        sreg = valor & 0xFF;
    }

    public boolean getFlag(int bit) {
        return ((sreg >> bit) & 1) == 1;
    }

    public void setFlag(int bit, boolean valor) {
        if (valor) {
            sreg |= (1 << bit);
        } else {
            sreg &= ~(1 << bit);
        }
        sreg &= 0xFF;
    }

    public boolean isC() { return getFlag(BIT_C); }
    public boolean isZ() { return getFlag(BIT_Z); }
    public boolean isN() { return getFlag(BIT_N); }
    public boolean isV() { return getFlag(BIT_V); }
    public boolean isH() { return getFlag(BIT_H); }
    public boolean isS() { return getFlag(BIT_S); }
    public boolean isI() { return getFlag(BIT_I); }

    /** Texto corto de las banderas para el panel de depuración: "Z=0 C=1 N=0 V=0". */
    public String textoBanderas() {
        return String.format("C=%d Z=%d N=%d V=%d H=%d S=%d T=%d I=%d",
                isC() ? 1 : 0, isZ() ? 1 : 0, isN() ? 1 : 0, isV() ? 1 : 0,
                isH() ? 1 : 0, isS() ? 1 : 0, getFlag(BIT_T) ? 1 : 0, isI() ? 1 : 0);
    }

    // ---------------------------------- ALU -----------------------------------
    // Todas las operaciones devuelven el resultado de 8 bits y actualizan las banderas.
    // CP/CPC no guardan el resultado: el Controlador simplemente descarta el valor.

    /** ADD / ADC: suma con acarreo de entrada opcional. */
    public int suma(int a, int b, boolean acarreoEntrada) {
        int cin = acarreoEntrada ? 1 : 0;
        int total = a + b + cin;
        int r = total & 0xFF;
        boolean c = total > 0xFF;
        boolean h = ((a & 0x0F) + (b & 0x0F) + cin) > 0x0F;
        boolean v = ((~(a ^ b) & (a ^ r)) & 0x80) != 0;
        fijarResultado(r, v);
        setFlag(BIT_C, c);
        setFlag(BIT_H, h);
        return r;
    }

    /** SUB / SBC / CP / CPC / CPI / NEG: resta con préstamo opcional. C = préstamo. */
    public int resta(int a, int b, boolean prestamoEntrada) {
        int cin = prestamoEntrada ? 1 : 0;
        int total = a - b - cin;
        int r = total & 0xFF;
        boolean c = total < 0;                                   // préstamo sin signo
        boolean h = ((a & 0x0F) - (b & 0x0F) - cin) < 0;         // préstamo desde el bit 3
        boolean v = (((a ^ b) & (a ^ r)) & 0x80) != 0;           // desbordamiento con signo
        fijarResultado(r, v);
        setFlag(BIT_C, c);
        setFlag(BIT_H, h);
        return r;
    }

    /** AND: V se limpia, C no se modifica. */
    public int y(int a, int b) {
        int r = a & b;
        fijarResultado(r, false);
        return r;
    }

    /** OR: V se limpia, C no se modifica. */
    public int o(int a, int b) {
        int r = a | b;
        fijarResultado(r, false);
        return r;
    }

    /** EOR (XOR): V se limpia, C no se modifica. */
    public int xor(int a, int b) {
        int r = a ^ b;
        fijarResultado(r, false);
        return r;
    }

    /** COM: complemento a uno. C=1, V=0. */
    public int complemento(int a) {
        int r = (~a) & 0xFF;
        fijarResultado(r, false);
        setFlag(BIT_C, true);
        return r;
    }

    /** INC: incrementa. V=1 si el operando era 0x7F; C no se modifica. */
    public int incremento(int a) {
        int r = (a + 1) & 0xFF;
        fijarResultado(r, a == 0x7F);
        return r;
    }

    /** DEC: decrementa. V=1 si el operando era 0x80; C no se modifica. */
    public int decremento(int a) {
        int r = (a - 1) & 0xFF;
        fijarResultado(r, a == 0x80);
        return r;
    }

    /** NEG: negación en complemento a dos (0 − Rd). */
    public int negativo(int a) {
        return resta(0, a, false);
    }

    /** SWAP: intercambia nibbles. No modifica banderas. */
    public int intercambiarNibbles(int a) {
        return ((a << 4) | (a >> 4)) & 0xFF;
    }

    /** LSL: desplazamiento lógico a la izquierda (= ADD Rd,Rd). */
    public int desplazarIzquierda(int a) {
        return suma(a, a, false);
    }

    /** ROL: rotación a la izquierda a través del acarreo (= ADC Rd,Rd). */
    public int rotarIzquierda(int a) {
        return suma(a, a, isC());
    }

    /** LSR: desplazamiento lógico a la derecha (N=0, V=C). */
    public int desplazarDerecha(int a) {
        boolean c = (a & 0x01) != 0;
        int r = (a >> 1) & 0xFF;
        fijarResultado(r, c);           // N=0 (bit7 limpio), así que V = N xor C = C
        setFlag(BIT_C, c);
        return r;
    }

    /** ASR: desplazamiento aritmético a la derecha (conserva el signo). */
    public int desplazarDerechaAritmetico(int a) {
        boolean c = (a & 0x01) != 0;
        int r = ((a >> 1) | (a & 0x80)) & 0xFF;
        boolean n = (r & 0x80) != 0;
        fijarResultado(r, n ^ c);
        setFlag(BIT_C, c);
        return r;
    }

    /** ROR: rotación a la derecha a través del acarreo. */
    public int rotarDerecha(int a) {
        boolean c = (a & 0x01) != 0;
        boolean bitAlto = isC();
        int r = ((a >> 1) | (bitAlto ? 0x80 : 0)) & 0xFF;
        boolean n = (r & 0x80) != 0;
        fijarResultado(r, n ^ c);
        setFlag(BIT_C, c);
        return r;
    }

    /** N, Z, S (y V, cuando se pasa) a partir del resultado. */
    private void fijarResultado(int r, boolean v) {
        boolean n = (r & 0x80) != 0;
        setFlag(BIT_N, n);
        setFlag(BIT_Z, r == 0);
        setFlag(BIT_V, v);
        setFlag(BIT_S, n ^ v);
    }

    // ------------------------ Acondicionamiento de señales ------------------------

    /** Convierte un valor analógico en binario con un umbral (0 o 1). */
    public int umbral(int valor, int limiar) {
        return valor >= limiar ? 1 : 0;
    }

    /**
     * Umbral con histéresis: evita el rebote alrededor del límite.
     * @param estadoAnterior 0 o 1 (último valor decidido)
     * @return nuevo valor 0/1
     */
    public int umbralConHistesis(int valor, int limiar, int margen, int estadoAnterior) {
        if (estadoAnterior == 1) {
            return valor >= (limiar - margen) ? 1 : 0;
        }
        return valor >= (limiar + margen) ? 1 : 0;
    }

    /** Promedio aritmético de un conjunto de muestras (redondeado a 2 decimales). */
    public double promedio(int[] muestras) {
        if (muestras == null || muestras.length == 0) {
            return 0;
        }
        double suma = 0;
        for (int m : muestras) {
            suma += m;
        }
        return Math.round((suma / muestras.length) * 100.0) / 100.0;
    }

    /** Desviación estándar de las muestras (ruido de la señal). */
    public double desviacionEstandar(int[] muestras) {
        if (muestras == null || muestras.length < 2) {
            return 0;
        }
        double prom = promedio(muestras);
        double acum = 0;
        for (int m : muestras) {
            acum += (m - prom) * (m - prom);
        }
        return Math.round(Math.sqrt(acum / muestras.length) * 100.0) / 100.0;
    }

    /**
     * Filtro de promedio móvil con ventana fija: suaviza el ruido de una señal
     * (p. ej. la lectura del potenciómetro).
     */
    public static class FiltroPromedioMovil {
        private final double[] ventana;
        private int contador;
        private int indice;

        public FiltroPromedioMovil(int tamanoVentana) {
            if (tamanoVentana <= 0) {
                throw new IllegalArgumentException("La ventana debe ser mayor que cero");
            }
            this.ventana = new double[tamanoVentana];
        }

        /** Agrega una muestra y devuelve el promedio de la ventana. */
        public double agregar(double muestra) {
            ventana[indice] = muestra;
            indice = (indice + 1) % ventana.length;
            if (contador < ventana.length) {
                contador++;
            }
            double suma = 0;
            for (int i = 0; i < contador; i++) {
                suma += ventana[i];
            }
            return Math.round((suma / contador) * 100.0) / 100.0;
        }

        public int muestras() {
            return contador;
        }
    }

    /**
     * Filtro antirrebote: sólo acepta un cambio de nivel si se mantiene durante
     * varias muestras consecutivas (señal de un botón mecánico).
     */
    public static class FiltroAntirrebote {
        private final int muestrasRequeridas;
        private boolean estable;
        private boolean pendiente;
        private int conteo;

        public FiltroAntirrebote(int muestrasRequeridas) {
            this.muestrasRequeridas = Math.max(1, muestrasRequeridas);
            this.estable = false;
        }

        /** Alimenta el filtro con la lectura cruda y devuelve el nivel ya filtrado. */
        public boolean actualizar(boolean lecturaCruda) {
            if (lecturaCruda == estable) {
                pendiente = false;
                conteo = 0;
                return estable;
            }
            if (lecturaCruda != pendiente) {
                pendiente = lecturaCruda;
                conteo = 1;
            } else {
                conteo++;
            }
            if (conteo >= muestrasRequeridas) {
                estable = pendiente;
                conteo = 0;
            }
            return estable;
        }

        public boolean getNivel() {
            return estable;
        }
    }
}
