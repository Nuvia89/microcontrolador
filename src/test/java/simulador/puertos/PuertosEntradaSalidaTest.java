package simulador.puertos;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import simulador.almacenamiento.AlmacenamientoDatos;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias de los puertos ({@link PuertosEntradaSalida}): captura de
 * señales externas, escritura de salidas, ADC, Timer0 e interrupción INT0.
 */
class PuertosEntradaSalidaTest {

    private AlmacenamientoDatos m;
    private PuertosEntradaSalida puertos;

    @BeforeEach
    void setUp() {
        m = new AlmacenamientoDatos();
        puertos = new PuertosEntradaSalida(m);
    }

    // --------------------------- Direcciones DDR/PORT/PIN ---------------------

    @Test
    @DisplayName("Las direcciones DDRx/PORTx/PINx coinciden con el ATmega328P")
    void direcciones() {
        assertEquals(0x23, PuertosEntradaSalida.DIR_PINB);
        assertEquals(0x24, PuertosEntradaSalida.DIR_DDRB);
        assertEquals(0x25, PuertosEntradaSalida.DIR_PORTB);
        assertEquals(0x2A, PuertosEntradaSalida.DIR_DDRD);
        assertEquals(0x2B, PuertosEntradaSalida.DIR_PORTD);
        assertEquals(0x5F, AlmacenamientoDatos.DIR_SREG);
    }

    @Test
    @DisplayName("Al iniciar los tres puertos son entradas con latch en 0")
    void estadoInicial() {
        for (int p = 0; p < 3; p++) {
            assertEquals(0, puertos.leerDdr(p), "DDR=0 (entrada)");
            assertEquals(0, puertos.leerLatch(p), "PORT=0");
            assertFalse(puertos.esSalida(p, 0));
        }
    }

    // ------------------------------ E/S digitales ------------------------------

    @Test
    @DisplayName("Un pin de salida (DDR=1) refleja el latch PORT")
    void pinDeSalida() {
        m.escribirByte(PuertosEntradaSalida.DIR_DDRB, 0xFF);   // todo salida
        m.escribirByte(PuertosEntradaSalida.DIR_PORTB, 0b0000_1010);

        assertEquals(0b0000_1010, puertos.leerPuerto(PuertosEntradaSalida.PUERTO_B));
        assertEquals(1, puertos.leerPin(PuertosEntradaSalida.PUERTO_B, 1));
        assertEquals(0, puertos.leerPin(PuertosEntradaSalida.PUERTO_B, 0));
        assertTrue(puertos.esSalida(PuertosEntradaSalida.PUERTO_B, 1));
    }

    @Test
    @DisplayName("Un pin de entrada (DDR=0) lee la señal externa del tablero")
    void pinDeEntradaConSenalExterna() {
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 3,
                PuertosEntradaSalida.ALTO);

        assertEquals(PuertosEntradaSalida.ALTO,
                puertos.leerPin(PuertosEntradaSalida.PUERTO_D, 3));
        assertEquals(0b0000_1000, puertos.leerPuerto(PuertosEntradaSalida.PUERTO_D));
        assertEquals(PuertosEntradaSalida.ALTO,
                puertos.getSenalExterna(PuertosEntradaSalida.PUERTO_D, 3));
    }

    @Test
    @DisplayName("Sin señal externa, un pin de entrada lee el latch (pull-up)")
    void pinDeEntradaSinSenal() {
        m.escribirByte(PuertosEntradaSalida.DIR_PORTD, 0b0000_0100);   // pull-up PD2
        assertEquals(1, puertos.leerPin(PuertosEntradaSalida.PUERTO_D, 2),
                "PORT=1 con DDR=0 activa la resistencia de pull-up");

        m.escribirByte(PuertosEntradaSalida.DIR_PORTD, 0);
        assertEquals(0, puertos.leerPin(PuertosEntradaSalida.PUERTO_D, 2),
                "pin flotante se lee 0");
    }

    @Test
    @DisplayName("La señal externa no afecta a un pin configurado como salida")
    void senalExternaIgnoradaEnSalida() {
        m.escribirByte(PuertosEntradaSalida.DIR_DDRB, 0x01);            // PB0 salida
        m.escribirByte(PuertosEntradaSalida.DIR_PORTB, 0x00);
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_B, 0,
                PuertosEntradaSalida.ALTO);

        assertEquals(0, puertos.leerPin(PuertosEntradaSalida.PUERTO_B, 0),
                "con DDR=1 manda el latch PORT");
    }

    @Test
    @DisplayName("Un nivel flotante del tablero vuelve a leer el latch")
    void senalFlotante() {
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_C, 0,
                PuertosEntradaSalida.ALTO);
        assertEquals(1, puertos.leerPin(PuertosEntradaSalida.PUERTO_C, 0));

        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_C, 0,
                PuertosEntradaSalida.FLUTUANTE);
        assertEquals(0, puertos.leerPin(PuertosEntradaSalida.PUERTO_C, 0));
    }

    @Test
    @DisplayName("Puerto o bit inválidos lanzan excepción")
    void validaciones() {
        assertThrows(IllegalArgumentException.class, () -> puertos.leerPin(3, 0));
        assertThrows(IllegalArgumentException.class, () -> puertos.leerPin(0, 8));
        assertThrows(IllegalArgumentException.class, () -> puertos.leerPuerto(-1));
    }

    // ------------------------------ Observadores ------------------------------

    @Test
    @DisplayName("Los observadores se avisan cuando cambia un puerto")
    void observadores() {
        final int[] avisos = {0};
        ObservadorPuertos obs = () -> avisos[0]++;
        puertos.agregarObservador(obs);

        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_B, 5,
                PuertosEntradaSalida.ALTO);
        assertEquals(1, avisos[0]);

        puertos.avisarCambio();
        assertEquals(2, avisos[0]);

        puertos.quitarObservador(obs);
        puertos.avisarCambio();
        assertEquals(2, avisos[0], "ya no debe avisar tras quitarse");
    }

    @Test
    @DisplayName("Agregar dos veces el mismo observador no duplica avisos")
    void observadorDuplicado() {
        final int[] avisos = {0};
        ObservadorPuertos obs = () -> avisos[0]++;
        puertos.agregarObservador(obs);
        puertos.agregarObservador(obs);

        puertos.avisarCambio();
        assertEquals(1, avisos[0]);
    }

    // --------------------------------- ADC -----------------------------------

    @Test
    @DisplayName("La conversión ADC toma el valor del canal indicado por ADMUX")
    void conversionAdc() {
        puertos.escribirSenalAnalogica(3, 777);
        m.escribirByte(PuertosEntradaSalida.DIR_ADMUX, 0x03);           // canal 3
        assertEquals(3, puertos.getCanalAdc());

        // Arrancar la conversión (bit ADSC=6) dispara muestreo instantáneo
        m.escribirByte(PuertosEntradaSalida.DIR_ADCSRA, 1 << PuertosEntradaSalida.BIT_ADSC);

        assertEquals(777, puertos.getMuestraAdc());
        assertEquals(0, (puertos.getAdcsra() >> PuertosEntradaSalida.BIT_ADSC) & 1,
                "ADSC vuelve a 0 al terminar");
        assertEquals(1, (puertos.getAdcsra() >> PuertosEntradaSalida.BIT_ADIF) & 1,
                "ADIF indica conversión lista");
    }

    @Test
    @DisplayName("Leer ADCL dispara también la conversión")
    void leerAdclDisparaConversion() {
        puertos.escribirSenalAnalogica(0, 1023);
        m.escribirByte(PuertosEntradaSalida.DIR_ADMUX, 0x00);

        int bajo = m.leerByte(PuertosEntradaSalida.DIR_ADCL);
        int alto = m.leerByte(PuertosEntradaSalida.DIR_ADCH);

        assertEquals(1023 & 0xFF, bajo);
        assertEquals(1023 >> 8, alto);
        assertEquals(1023, puertos.getMuestraAdc());
    }

    @Test
    @DisplayName("El valor analógico del tablero se recorta a 0–1023")
    void senalAnalogicaRango() {
        puertos.escribirSenalAnalogica(0, 5000);
        assertEquals(1023, puertos.leerSenalAnalogica(0));

        puertos.escribirSenalAnalogica(0, -20);
        assertEquals(0, puertos.leerSenalAnalogica(0));

        assertThrows(IllegalArgumentException.class,
                () -> puertos.escribirSenalAnalogica(16, 100));
        assertEquals(0, puertos.leerSenalAnalogica(99), "canal inválido se lee 0");
    }

    // -------------------------------- Timer0 ---------------------------------

    @Test
    @DisplayName("Con prescalador 1 el Timer0 avanza un conteo por tick")
    void timer0Prescalador1() {
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x01);          // CS=1 → /1
        puertos.tick();
        puertos.tick();

        assertEquals(2, puertos.getTcnt0());
        assertEquals(0, puertos.getTifr0(), "TOV0 aún no se desborda");
    }

    @Test
    @DisplayName("Sin prescalador (CS=0) el Timer0 no cuenta")
    void timer0Detenido() {
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x00);
        for (int i = 0; i < 10; i++) {
            puertos.tick();
        }
        assertEquals(0, puertos.getTcnt0());
    }

    @Test
    @DisplayName("Al desbordar 0xFF→0x00 se levanta la bandera TOV0")
    void timer0Desborda() {
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x01);
        m.escribirByte(PuertosEntradaSalida.DIR_TCNT0, 0xFE);

        puertos.tick();          // 0xFE → 0xFF
        assertEquals(0xFF, puertos.getTcnt0());
        assertEquals(0, puertos.getTifr0());

        puertos.tick();          // 0xFF → 0x00, desborda
        assertEquals(0, puertos.getTcnt0());
        assertEquals(1, puertos.getTifr0() & 1, "TOV0 debe estar en 1");
    }

    @Test
    @DisplayName("Escribir 1 en TIFR0 limpia la bandera TOV0")
    void limpiaTifr0() {
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x01);
        m.escribirByte(PuertosEntradaSalida.DIR_TCNT0, 0xFF);
        puertos.tick();
        assertEquals(1, puertos.getTifr0() & 1);

        m.escribirByte(PuertosEntradaSalida.DIR_TIFR0, 0xFF);   // escribir 1 limpia
        assertEquals(0, puertos.getTifr0());
    }

    @Test
    @DisplayName("Prescalador 8 retiene el conteo hasta 8 ticks")
    void timer0Prescalador8() {
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x02);
        for (int i = 0; i < 7; i++) {
            puertos.tick();
        }
        assertEquals(0, puertos.getTcnt0(), "aún no cumple 8 ciclos");

        puertos.tick();
        assertEquals(1, puertos.getTcnt0());
    }

    // --------------------------- Interrupción INT0 ----------------------------

    @Test
    @DisplayName("Flanco de subida en PD2 con EICRA=01 levanta INTF0")
    void flancoDeSubidaInt0() {
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x01);   // flanco de subida
        m.escribirByte(PuertosEntradaSalida.DIR_EIMSK, 0x01);   // INT0 habilitada
        assertEquals(0, puertos.getEifr());

        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);

        assertEquals(1, puertos.getEifr() & 1, "INTF0 debe estar pendiente");
        assertEquals(PuertosEntradaSalida.VECTOR_INT0, puertos.interrupcionPendiente());
    }

    @Test
    @DisplayName("Sin EIMSK habilitado no hay interrupción pendiente")
    void int0Deshabilitada() {
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x01);
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);

        assertEquals(1, puertos.getEifr() & 1, "la bandera se levanta");
        assertEquals(-1, puertos.interrupcionPendiente(), "pero EIMSK está en 0");
    }

    @Test
    @DisplayName("confirmarInterrupcion limpia INTF0 al atender el vector")
    void confirmaInt0() {
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x01);
        m.escribirByte(PuertosEntradaSalida.DIR_EIMSK, 0x01);
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);
        assertEquals(PuertosEntradaSalida.VECTOR_INT0, puertos.interrupcionPendiente());

        puertos.confirmarInterrupcion(PuertosEntradaSalida.VECTOR_INT0);
        assertEquals(0, puertos.getEifr());
        assertEquals(-1, puertos.interrupcionPendiente());
    }

    @Test
    @DisplayName("EICRA=00 (nivel bajo) no reacciona a un flanco de subida")
    void modoNivelNoGeneraFlanco() {
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x00);
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);

        assertEquals(0, puertos.getEifr(), "modo nivel no detecta flanco de subida");
    }

    @Test
    @DisplayName("EICRA=11 detecta cualquier cambio en PD2")
    void modoCualquierCambio() {
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x03);
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_D, 2,
                PuertosEntradaSalida.ALTO);

        assertEquals(1, puertos.getEifr() & 1);
    }

    @Test
    @DisplayName("La interrupción por desbordamiento del Timer0 se puede pendientear")
    void intPorDesbordamientoTimer0() {
        m.escribirByte(PuertosEntradaSalida.DIR_TIMSK0, 0x01);  // TOIE0
        m.escribirByte(PuertosEntradaSalida.DIR_TCCR0B, 0x01);
        m.escribirByte(PuertosEntradaSalida.DIR_TCNT0, 0xFF);
        puertos.tick();

        assertEquals(PuertosEntradaSalida.VECTOR_TIMER0_OVF,
                puertos.interrupcionPendiente());

        puertos.confirmarInterrupcion(PuertosEntradaSalida.VECTOR_TIMER0_OVF);
        assertEquals(-1, puertos.interrupcionPendiente());
    }

    @Test
    @DisplayName("reiniciar deja los periféricos en 0 pero conserva las señales")
    void reiniciarConservaSenales() {
        puertos.escribirSenalExterna(PuertosEntradaSalida.PUERTO_B, 0,
                PuertosEntradaSalida.ALTO);
        m.escribirByte(PuertosEntradaSalida.DIR_DDRB, 0xFF);
        m.escribirByte(PuertosEntradaSalida.DIR_EICRA, 0x03);

        puertos.reiniciar();

        assertEquals(0, puertos.leerDdr(PuertosEntradaSalida.PUERTO_B));
        assertEquals(0, puertos.getEicra());
        assertEquals(PuertosEntradaSalida.ALTO,
                puertos.getSenalExterna(PuertosEntradaSalida.PUERTO_B, 0),
                "el cableado físico no cambia al reiniciar");
    }

    @Test
    @DisplayName("resumen() lista los tres puertos en binario")
    void resumen() {
        String r = puertos.resumen();
        assertTrue(r.contains("PORTB="));
        assertTrue(r.contains("DDRC="));
        assertTrue(r.contains("PIND="));
    }
}
