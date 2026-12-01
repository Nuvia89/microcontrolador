package simulador.puertos;

import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.almacenamiento.RegistroMapeado;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

/**
 * Puertos de entrada/salida del ATmega328P simulado: captura y escritura de señales.
 *
 * Modela los tres puertos de 8 bits (B, C y D) con sus tres registros:
 *   DDRx  (dirección)  1 = salida, 0 = entrada
 *   PORTx (latch)      valor de salida / activación de la resistencia de pull-up
 *   PINx  (entrada)    nivel real que "ve" la CPU al leer el pin
 *
 * Además implementa los periféricos usados para capturar señales:
 *   - ADC (ADCL/ADCH/ADCSRA/ADCSRB/ADMUX): convierte la señal analógica del
 *     potenciómetro (0–1023) cuando se lee ADCL o se pone a 1 el bit ADSC.
 *   - Timer0 (TCCR0A/B, TCNT0, OCR0A/B, TIFR0, TIMSK0): cuenta con prescalador y
 *     genera la interrupción por desbordamiento (TOV0).
 *   - Interrupción externa INT0 (EICRA/EIMSK/EIFR): flanco en PD2.
 *
 * Las señales llegan desde el tablero mediante escribirSenalExterna /
 * escribirSenalAnalogica (modelo "push"): este módulo no conoce a la interfaz.
 */
public class PuertosEntradaSalida {

    // --------------------------------- Puertos --------------------------------
    public static final int PUERTO_B = 0;
    public static final int PUERTO_C = 1;
    public static final int PUERTO_D = 2;
    public static final String[] NOMBRES = {"B", "C", "D"};

    // Direcciones en el espacio de datos (ATmega328P)
    public static final int DIR_PINB = 0x23, DIR_DDRB = 0x24, DIR_PORTB = 0x25;
    public static final int DIR_PINC = 0x26, DIR_DDRC = 0x27, DIR_PORTC = 0x28;
    public static final int DIR_PIND = 0x29, DIR_DDRD = 0x2A, DIR_PORTD = 0x2B;
    public static final int DIR_EIFR = 0x3C, DIR_EIMSK = 0x3D;
    public static final int DIR_GTCCR = 0x43, DIR_TCCR0A = 0x44, DIR_TCCR0B = 0x45;
    public static final int DIR_TCNT0 = 0x46, DIR_OCR0A = 0x47, DIR_OCR0B = 0x48;
    public static final int DIR_TIFR0 = 0x55, DIR_EICRA = 0x69, DIR_TIMSK0 = 0x6E;
    public static final int DIR_ADCL = 0x78, DIR_ADCH = 0x79, DIR_ADCSRA = 0x7A;
    public static final int DIR_ADCSRB = 0x7B, DIR_ADMUX = 0x7C;

    // Niveles de una señal externa
    public static final int FLUTUANTE = -1;
    public static final int BAJO = 0;
    public static final int ALTO = 1;

    // Vectores de interrupción (direcciones de palabra en la Flash)
    public static final int VECTOR_RESET = 0;
    public static final int VECTOR_INT0 = 1;
    public static final int VECTOR_TIMER0_OVF = 8;

    // Bits de bandera/permiso
    public static final int BIT_INTF0 = 0;   // EIFR
    public static final int BIT_INT0 = 0;    // EIMSK
    public static final int BIT_TOV0 = 0;    // TIFR0
    public static final int BIT_TOIE0 = 0;   // TIMSK0
    public static final int BIT_ADIF = 4;    // ADCSRA
    public static final int BIT_ADSC = 6;    // ADCSRA
    public static final int BIT_ADEN = 7;    // ADCSRA
    public static final int BIT_ISC00 = 0;   // EICRA
    public static final int BIT_ISC01 = 1;   // EICRA

    // Prescaladores del Timer0 (TCCR0B, CS02:CS00 = 1..5)
    private static final int[] PRESCALADOS = {0, 1, 8, 64, 256, 1024, 0, 0};

    // -------------------------------- Estado ----------------------------------
    private final int[] port = new int[3];   // latch de salida PORTx
    private final int[] ddr = new int[3];    // dirección DDRx
    private final int[][] senalExterna = new int[3][8];   // nivel que llega del tablero
    private final int[] canalAnalogico = new int[16];     // 0..1023 por canal ADC

    private int admux, adcsra, adcsrb, muestraAdc;
    private int tccr0a, tccr0b, tcnt0, ocr0a, ocr0b, timsk0, tifr0;
    private int eicra, eimsk, eifr;
    private long acumuladoPrescaler;
    private int nivelAnteriorInt0;

    private final List<ObservadorPuertos> observadores = new ArrayList<>();

    public PuertosEntradaSalida(AlmacenamientoDatos almacenamiento) {
        reiniciarSenales();
        if (almacenamiento != null) {
            registrarPerifericos(almacenamiento);
        }
    }

    // --------------------------- Registro de periféricos -----------------------
    private void registrarPerifericos(AlmacenamientoDatos m) {
        // Puertos B, C y D: PIN (lectura), DDR (dirección) y PORT (latch)
        for (int p = 0; p < 3; p++) {
            final int puerto = p;
            reg(m, dirPin(p), () -> leerPuerto(puerto), v -> { /* escribir PIN no tiene efecto */ });
            reg(m, dirDdr(p), () -> ddr[puerto], v -> escribirDdr(puerto, v));
            reg(m, dirPort(p), () -> port[puerto], v -> escribirPort(puerto, v));
        }

        // ADC
        reg(m, DIR_ADMUX, () -> admux, v -> admux = v & 0xFF);
        reg(m, DIR_ADCSRB, () -> adcsrb, v -> adcsrb = v & 0xFF);
        reg(m, DIR_ADCSRA, () -> adcsra, v -> escribirAdcsra(v));
        reg(m, DIR_ADCL, () -> {               // leer ADCL dispara una conversión
            int bajo = realizarConversion() & 0xFF;
            return bajo;
        }, v -> { });
        reg(m, DIR_ADCH, () -> (muestraAdc >> 8) & 0x03, v -> { });

        // Timer0
        reg(m, DIR_TCCR0A, () -> tccr0a, v -> tccr0a = v & 0xFF);
        reg(m, DIR_TCCR0B, () -> tccr0b, v -> { tccr0b = v & 0xFF; acumuladoPrescaler = 0; });
        reg(m, DIR_TCNT0, () -> tcnt0, v -> tcnt0 = v & 0xFF);
        reg(m, DIR_OCR0A, () -> ocr0a, v -> ocr0a = v & 0xFF);
        reg(m, DIR_OCR0B, () -> ocr0b, v -> ocr0b = v & 0xFF);
        reg(m, DIR_GTCCR, () -> 0, v -> { });   // prescalador general (no modelado)
        reg(m, DIR_TIFR0, () -> tifr0, v -> tifr0 &= ~(v & 0xFF));   // escribir 1 limpia
        reg(m, DIR_TIMSK0, () -> timsk0, v -> timsk0 = v & 0xFF);

        // Interrupciones externas
        reg(m, DIR_EIFR, () -> eifr, v -> eifr &= ~(v & 0xFF));
        reg(m, DIR_EIMSK, () -> eimsk, v -> eimsk = v & 0xFF);
        reg(m, DIR_EICRA, () -> eicra, v -> eicra = v & 0x03);
    }

    private void reg(AlmacenamientoDatos m, int dir, IntSupplier lector, IntConsumer escritor) {
        m.registrarPeriferico(dir, new RegistroMapeado() {
            @Override
            public int leer() {
                return lector.getAsInt();
            }

            @Override
            public void escribir(int valor) {
                escritor.accept(valor);
            }
        });
    }

    private int dirPin(int p) {
        return p == PUERTO_B ? DIR_PINB : (p == PUERTO_C ? DIR_PINC : DIR_PIND);
    }

    private int dirDdr(int p) {
        return p == PUERTO_B ? DIR_DDRB : (p == PUERTO_C ? DIR_DDRC : DIR_DDRD);
    }

    private int dirPort(int p) {
        return p == PUERTO_B ? DIR_PORTB : (p == PUERTO_C ? DIR_PORTC : DIR_PORTD);
    }

    // ------------------------------- Reinicio ---------------------------------
    /**
     * Reinicio del micro: puertos a entrada con latch en 0 y periféricos en 0.
     * Ojo: las señales externas (cables, botones, potenciómetro) NO se borran, porque
     * el cableado físico no cambia al reiniciar el procesador.
     */
    public void reiniciar() {
        java.util.Arrays.fill(port, 0);
        java.util.Arrays.fill(ddr, 0);
        admux = adcsra = adcsrb = muestraAdc = 0;
        tccr0a = tccr0b = tcnt0 = ocr0a = ocr0b = timsk0 = tifr0 = 0;
        eicra = eimsk = eifr = 0;
        acumuladoPrescaler = 0;
        nivelAnteriorInt0 = leerPin(PUERTO_D, 2);
        notificar();
    }

    private void reiniciarSenales() {
        for (int p = 0; p < 3; p++) {
            for (int b = 0; b < 8; b++) {
                senalExterna[p][b] = FLUTUANTE;
            }
        }
        for (int c = 0; c < canalAnalogico.length; c++) {
            canalAnalogico[c] = 0;
        }
        nivelAnteriorInt0 = BAJO;
    }

    // --------------------------- Lectura de pines -----------------------------
    /**
     * Nivel lógico que la CPU ve al leer un pin:
     *  - si DDR=1 el pin es salida y refleja el latch PORT;
     *  - si DDR=0 manda la señal externa del tablero;
     *  - sin señal externa, manda el latch PORT (resistencia de pull-up si está en 1;
     *    si no, el pin flota y se lee 0).
     */
    public int leerPin(int puerto, int bit) {
        validarPuertoBit(puerto, bit);
        if (((ddr[puerto] >> bit) & 1) == 1) {
            return (port[puerto] >> bit) & 1;
        }
        int externo = senalExterna[puerto][bit];
        if (externo == ALTO || externo == BAJO) {
            return externo;
        }
        return (port[puerto] >> bit) & 1;   // pull-up (1) o flotante (0)
    }

    /** Los 8 niveles de un puerto como byte (0x00–0xFF). */
    public int leerPuerto(int puerto) {
        validarPuerto(puerto);
        int valor = 0;
        for (int b = 0; b < 8; b++) {
            if (leerPin(puerto, b) == ALTO) {
                valor |= (1 << b);
            }
        }
        return valor;
    }

    public int leerLatch(int puerto) {
        validarPuerto(puerto);
        return port[puerto];
    }

    public int leerDdr(int puerto) {
        validarPuerto(puerto);
        return ddr[puerto];
    }

    /** ¿Es el pin una salida? (DDR=1) */
    public boolean esSalida(int puerto, int bit) {
        return ((leerDdr(puerto) >> bit) & 1) == 1;
    }

    // ------------------------- Señales que llegan del tablero ------------------
    /**
     * El tablero avisa que cambió una señal externa conectada al pin.
     * @param nivel {@link #ALTO}, {@link #BAJO} o {@link #FLUTUANTE}
     */
    public void escribirSenalExterna(int puerto, int bit, int nivel) {
        validarPuertoBit(puerto, bit);
        int nuevo = (nivel == ALTO || nivel == BAJO) ? nivel : FLUTUANTE;
        if (senalExterna[puerto][bit] == nuevo) {
            return;
        }
        senalExterna[puerto][bit] = nuevo;
        evaluarFlancoInt0();
        notificar();
    }

    /** Nivel externo guardado (para diagnóstico del tablero). */
    public int getSenalExterna(int puerto, int bit) {
        validarPuertoBit(puerto, bit);
        return senalExterna[puerto][bit];
    }

    /** El tablero informa el valor analógico de un canal (potenciómetro, 0–1023). */
    public void escribirSenalAnalogica(int canal, int valor) {
        if (canal < 0 || canal >= canalAnalogico.length) {
            throw new IllegalArgumentException("Canal ADC inválido: " + canal);
        }
        canalAnalogico[canal] = Math.max(0, Math.min(1023, valor));
    }

    public int leerSenalAnalogica(int canal) {
        if (canal < 0 || canal >= canalAnalogico.length) {
            return 0;
        }
        return canalAnalogico[canal];
    }

    // ------------------------------ Escrituras --------------------------------
    private void escribirPort(int puerto, int valor) {
        port[puerto] = valor & 0xFF;
        evaluarFlancoInt0();      // cambiar el pull-up puede cambiar el nivel de PD2
        notificar();
    }

    private void escribirDdr(int puerto, int valor) {
        ddr[puerto] = valor & 0xFF;
        evaluarFlancoInt0();
        notificar();
    }

    private void escribirAdcsra(int valor) {
        adcsra = valor & 0xFF;
        if (((adcsra >> BIT_ADSC) & 1) == 1) {
            realizarConversion();   // la conversión termina "instantáneamente"
        }
    }

    /** Conversión analógica: muestrea el canal indicado por ADMUX. */
    private int realizarConversion() {
        int canal = admux & 0x0F;
        muestraAdc = leerSenalAnalogica(canal);
        adcsra |= (1 << BIT_ADIF);          // bandera de conversión lista
        adcsra &= ~(1 << BIT_ADSC);         // ADSC vuelve a 0 al terminar
        return muestraAdc;
    }

    // --------------------------------- ADC ------------------------------------
    /** Último resultado convertido (0–1023). */
    public int getMuestraAdc() {
        return muestraAdc;
    }

    public int getAdmux() { return admux; }
    public int getAdcsra() { return adcsra; }

    /** Canal seleccionado en ADMUX (0–15). */
    public int getCanalAdc() {
        return admux & 0x0F;
    }

    // -------------------------------- Timer0 ----------------------------------
    /**
     * Avanza un ciclo del reloj del sistema. El Timer0 cuenta con prescalador;
     * al desbordar (0xFF → 0x00) se pone la bandera TOV0.
     */
    public void tick() {
        int cs = tccr0b & 0x07;
        int divisor = PRESCALADOS[cs];
        if (divisor == 0) {
            return;                     // Timer detenido (CS = 0, 6 o 7)
        }
        acumuladoPrescaler++;
        if (acumuladoPrescaler < divisor) {
            return;
        }
        acumuladoPrescaler = 0;
        int antes = tcnt0;
        tcnt0 = (tcnt0 + 1) & 0xFF;
        if (antes == 0xFF) {
            tifr0 |= (1 << BIT_TOV0);
            notificar();
        }
    }

    public int getTcnt0() { return tcnt0; }
    public int getTccr0b() { return tccr0b; }
    public int getTccr0a() { return tccr0a; }
    public int getTifr0() { return tifr0; }
    public int getTimsk0() { return timsk0; }
    public int getOcr0a() { return ocr0a; }
    public int getOcr0b() { return ocr0b; }

    // --------------------------- Interrupciones -------------------------------
    /**
     * Detección de flanco en PD2 según EICRA (ISC01:ISC00):
     *  1 = flanco de subida, 2 = flanco de bajada, 3 = cualquier cambio.
     */
    private void evaluarFlancoInt0() {
        int ahora = leerPin(PUERTO_D, 2);
        int antes = nivelAnteriorInt0;
        nivelAnteriorInt0 = ahora;
        if (antes == ahora) {
            return;
        }
        int modo = eicra & 0x03;
        boolean flanco = (modo == 1 && ahora == ALTO)
                || (modo == 2 && ahora == BAJO)
                || (modo == 3);
        if (flanco) {
            eifr |= (1 << BIT_INTF0);
        }
    }

    /**
     * @return dirección de palabra del vector de la interrupción pendiente, o −1 si
     *         no hay ninguna (o están deshabilitadas con CLI).
     */
    public int interrupcionPendiente() {
        if (((eimsk >> BIT_INT0) & 1) == 1 && ((eifr >> BIT_INTF0) & 1) == 1) {
            return VECTOR_INT0;
        }
        if (((timsk0 >> BIT_TOIE0) & 1) == 1 && ((tifr0 >> BIT_TOV0) & 1) == 1) {
            return VECTOR_TIMER0_OVF;
        }
        return -1;
    }

    /** Limpia la bandera de la interrupción que acaba de atender el Controlador. */
    public void confirmarInterrupcion(int vector) {
        if (vector == VECTOR_INT0) {
            eifr &= ~(1 << BIT_INTF0);
        } else if (vector == VECTOR_TIMER0_OVF) {
            tifr0 &= ~(1 << BIT_TOV0);
        }
    }

    public int getEicra() { return eicra; }
    public int getEimsk() { return eimsk; }
    public int getEifr() { return eifr; }

    // ------------------------------ Observadores ------------------------------
    public void agregarObservador(ObservadorPuertos observador) {
        if (!observadores.contains(observador)) {
            observadores.add(observador);
        }
    }

    public void quitarObservador(ObservadorPuertos observador) {
        observadores.remove(observador);
    }

    private void notificar() {
        for (ObservadorPuertos o : new ArrayList<>(observadores)) {
            o.puertosActualizados();
        }
    }

    /** Fuerza una notificación (la usa el tablero tras mover un potenciómetro). */
    public void avisarCambio() {
        notificar();
    }

    // ------------------------- Resumen para la UI -----------------------------
    /** Resumen de los tres puertos para el panel de depuración. */
    public String resumen() {
        StringBuilder sb = new StringBuilder();
        for (int p = 0; p < 3; p++) {
            sb.append(String.format("PORT%s=%s DDR%s=%s PIN%s=%s%n",
                    NOMBRES[p], simulador.util.Hex.binario(leerLatch(p), 8),
                    NOMBRES[p], simulador.util.Hex.binario(leerDdr(p), 8),
                    NOMBRES[p], simulador.util.Hex.binario(leerPuerto(p), 8)));
        }
        return sb.toString();
    }

    // ------------------------------ Validaciones ------------------------------
    private void validarPuerto(int puerto) {
        if (puerto < PUERTO_B || puerto > PUERTO_D) {
            throw new IllegalArgumentException("Puerto inválido: " + puerto + " (se esperaba B, C o D)");
        }
    }

    private void validarPuertoBit(int puerto, int bit) {
        validarPuerto(puerto);
        if (bit < 0 || bit > 7) {
            throw new IllegalArgumentException("Bit inválido: " + bit + " (se esperaba 0–7)");
        }
    }
}
