package simulador.procesamiento;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias de la ALU ({@link ProcesamientoSenales}).
 * Los valores esperados se tomaron del AVR Instruction Set Manual (DS40002198A),
 * sección "Instruction Set Summary" (semántica de las banderas C, Z, N, V, H, S).
 */
class ProcesamientoSenalesTest {

    private ProcesamientoSenales alu;

    @BeforeEach
    void setUp() {
        alu = new ProcesamientoSenales();
    }

    // ------------------------------- ADD / ADC --------------------------------

    @Test
    @DisplayName("ADD: 0xFF + 1 = 0x00 con C=1, Z=1 y H=1 (acarreo desde el bit 3)")
    void sumaDesbordaConAcarreo() {
        int r = alu.suma(0xFF, 0x01, false);

        assertEquals(0x00, r);
        assertTrue(alu.isC(), "C debe ser 1 hubo acarreo desde el bit 7");
        assertTrue(alu.isZ(), "Z debe ser 1 porque el resultado es 0");
        assertTrue(alu.isH(), "H debe ser 1 hubo acarreo desde el bit 3");
        assertFalse(alu.isN(), "N=0 porque el bit 7 del resultado es 0");
        assertFalse(alu.isV(), "V=0: 0xFF+1 no desborda con signo");
    }

    @Test
    @DisplayName("ADD con signo: 0x7F + 1 = 0x80 desborda (V=1, N=1, S=1)")
    void sumaConSignoDesborda() {
        int r = alu.suma(0x7F, 0x01, false);

        assertEquals(0x80, r);
        assertTrue(alu.isV(), "V=1: positivo + positivo = negativo");
        assertTrue(alu.isN());
        assertFalse(alu.isS(), "S = N xor V = 1 xor 1 = 0 (signo aparente no cambia)");
        assertFalse(alu.isC());
    }

    @Test
    @DisplayName("ADC: 0xFF + 0 + C(1) = 0x00 con C=1")
    void sumaConAcarreoDeEntrada() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.suma(0xFF, 0x00, true);

        assertEquals(0x00, r);
        assertTrue(alu.isC());
        assertTrue(alu.isZ());
    }

    // ------------------------------- SUB / SBC --------------------------------

    @Test
    @DisplayName("SUB: 0x00 - 1 = 0xFF con C=1 (préstamo) y N=1")
    void restaConPrestamo() {
        int r = alu.resta(0x00, 0x01, false);

        assertEquals(0xFF, r);
        assertTrue(alu.isC(), "C=1 porque hubo préstamo");
        assertTrue(alu.isN());
        assertFalse(alu.isZ());
        assertTrue(alu.isH(), "H=1 hubo préstamo desde el bit 3");
    }

    @Test
    @DisplayName("SUB: 0x80 - 1 = 0x7F desborda con signo (V=1)")
    void restaConSignoDesborda() {
        int r = alu.resta(0x80, 0x01, false);

        assertEquals(0x7F, r);
        assertTrue(alu.isV(), "V=1: negativo - positivo = positivo");
        assertFalse(alu.isN());
        assertTrue(alu.isS());
        assertFalse(alu.isC());
    }

    @Test
    @DisplayName("SUB igual que CP: 5 - 5 = 0 con Z=1 y C=0")
    void restaIgualDaCero() {
        int r = alu.resta(5, 5, false);

        assertEquals(0, r);
        assertTrue(alu.isZ());
        assertFalse(alu.isC());
    }

    @Test
    @DisplayName("SBC con préstamo de entrada: 10 - 5 - 1 = 4")
    void restaConPrestamoDeEntrada() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.resta(10, 5, true);

        assertEquals(4, r);
        assertFalse(alu.isC());
    }

    // -------------------------- AND / OR / EOR --------------------------------

    @Test
    @DisplayName("AND limpia V pero NO modifica C")
    void andNoModificaAcarreo() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.y(0xF0, 0x3C);

        assertEquals(0x30, r);
        assertFalse(alu.isV(), "AND siempre limpia V");
        assertTrue(alu.isC(), "AND no debe tocar C");
        assertFalse(alu.isZ());
    }

    @Test
    @DisplayName("OR limpia V y no modifica C")
    void orNoModificaAcarreo() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.o(0x0F, 0xF0);

        assertEquals(0xFF, r);
        assertFalse(alu.isV());
        assertTrue(alu.isC());
    }

    @Test
    @DisplayName("EOR de un valor consigo mismo da 0 con Z=1")
    void eorPropioDaCero() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.xor(0xAA, 0xAA);

        assertEquals(0, r);
        assertTrue(alu.isZ());
        assertFalse(alu.isV());
        assertTrue(alu.isC(), "EOR no debe tocar C");
    }

    // --------------------------- Un solo operando -----------------------------

    @Test
    @DisplayName("COM: ~0x0F = 0xF0 con C=1 y V=0")
    void complemento() {
        int r = alu.complemento(0x0F);

        assertEquals(0xF0, r);
        assertTrue(alu.isC(), "COM siempre pone C=1");
        assertFalse(alu.isV(), "COM siempre limpia V");
    }

    @Test
    @DisplayName("INC 0x7F = 0x80 desborda (V=1) pero no toca C")
    void incrementoDesborda() {
        alu.setFlag(ProcesamientoSenales.BIT_C, false);
        int r = alu.incremento(0x7F);

        assertEquals(0x80, r);
        assertTrue(alu.isV(), "V=1 cuando el operando era 0x7F");
        assertFalse(alu.isC(), "INC no modifica C");
    }

    @Test
    @DisplayName("DEC 0x80 = 0x7F desborda (V=1) pero no toca C")
    void decrementoDesborda() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.decremento(0x80);

        assertEquals(0x7F, r);
        assertTrue(alu.isV(), "V=1 cuando el operando era 0x80");
        assertTrue(alu.isC(), "DEC no modifica C");
    }

    @Test
    @DisplayName("NEG: -(0x01) = 0xFF con C=1")
    void negacion() {
        int r = alu.negativo(0x01);

        assertEquals(0xFF, r);
        assertTrue(alu.isC());
        assertTrue(alu.isN());
    }

    @Test
    @DisplayName("SWAP intercambia nibbles sin tocar banderas")
    void swapNoTocaBanderas() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int antes = alu.getSreg();

        assertEquals(0xAB, alu.intercambiarNibbles(0xBA));
        assertEquals(antes, alu.getSreg(), "SWAP no modifica SREG");
    }

    // --------------------------------- Rotaciones ------------------------------

    @Test
    @DisplayName("LSL 0x80 = 0x00 con C=1 (el bit 7 sale por C)")
    void desplazarIzquierda() {
        int r = alu.desplazarIzquierda(0x80);

        assertEquals(0x00, r);
        assertTrue(alu.isC());
        assertTrue(alu.isZ());
    }

    @Test
    @DisplayName("LSR 0x01 = 0x00 con C=1, N=0 y V=C=1")
    void desplazarDerecha() {
        int r = alu.desplazarDerecha(0x01);

        assertEquals(0x00, r);
        assertTrue(alu.isC());
        assertFalse(alu.isN());
        assertTrue(alu.isV(), "V = N xor C = C cuando N=0");
    }

    @Test
    @DisplayName("ASR 0x80 = 0xC0 conserva el signo (N=1, C=0)")
    void desplazarDerechaAritmetico() {
        int r = alu.desplazarDerechaAritmetico(0x80);

        assertEquals(0xC0, r);
        assertTrue(alu.isN());
        assertFalse(alu.isC());
    }

    @Test
    @DisplayName("ROL: 0x80 con C=1 da 0x01 con C=1 (entra por el bit 7)")
    void rotarIzquierda() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        int r = alu.rotarIzquierda(0x80);

        assertEquals(0x01, r);
        assertTrue(alu.isC());
    }

    @Test
    @DisplayName("ROR: 0x01 con C=0 da 0x00 con C=1")
    void rotarDerecha() {
        alu.setFlag(ProcesamientoSenales.BIT_C, false);
        int r = alu.rotarDerecha(0x01);

        assertEquals(0x00, r);
        assertTrue(alu.isC());
        assertFalse(alu.isZ() && !alu.isC());
    }

    // ------------------------------ Banderas ----------------------------------

    @Test
    @DisplayName("setFlag/getFlag y textoBanderas reflejan el estado")
    void banderas() {
        alu.setFlag(ProcesamientoSenales.BIT_Z, true);
        alu.setFlag(ProcesamientoSenales.BIT_I, true);

        assertTrue(alu.isZ());
        assertTrue(alu.isI());
        assertFalse(alu.isC());
        assertEquals(0b1000_0010, alu.getSreg());

        String texto = alu.textoBanderas();
        assertTrue(texto.contains("Z"));
        assertTrue(texto.contains("1"), "Z debe aparecer activa: " + texto);
    }

    @Test
    @DisplayName("reiniciar deja SREG en 0")
    void reiniciar() {
        alu.setFlag(ProcesamientoSenales.BIT_C, true);
        alu.reiniciar();

        assertEquals(0, alu.getSreg());
    }

    // ------------------------ Acondicionamiento de señales ---------------------

    @Test
    @DisplayName("umbral convierte un valor analógico en 0/1")
    void umbral() {
        assertEquals(1, alu.umbral(512, 512));
        assertEquals(1, alu.umbral(1023, 512));
        assertEquals(0, alu.umbral(511, 512));
        assertEquals(0, alu.umbral(0, 1));
    }

    @Test
    @DisplayName("umbral con histéresis evita el rebote alrededor del límite")
    void umbralConHistesis() {
        // Estado bajo: exige superar limiar + margen para subir
        assertEquals(0, alu.umbralConHistesis(514, 512, 5, 0));
        assertEquals(1, alu.umbralConHistesis(517, 512, 5, 0));

        // Estado alto: se mantiene hasta bajar de limiar - margen
        assertEquals(1, alu.umbralConHistesis(510, 512, 5, 1));
        assertEquals(0, alu.umbralConHistesis(500, 512, 5, 1));
    }

    @Test
    @DisplayName("promedio y desviación estándar de las muestras")
    void promedioYDesviacion() {
        assertEquals(2.5, alu.promedio(new int[]{1, 2, 3, 4}), 0.001);
        assertEquals(0.0, alu.promedio(new int[0]), 0.001);
        assertEquals(0.0, alu.promedio(null), 0.001);
        // Muestras con desviación estándar poblacional exacta = 2
        assertEquals(2.0, alu.desviacionEstandar(new int[]{2, 4, 4, 4, 5, 5, 7, 9}), 0.01);
        assertEquals(0.0, alu.desviacionEstandar(new int[]{5, 5, 5}), 0.01);
    }

    // --------------------------------- Filtros --------------------------------

    @Test
    @DisplayName("Filtro de promedio móvil suaviza el ruido del potenciómetro")
    void filtroPromedioMovil() {
        ProcesamientoSenales.FiltroPromedioMovil f =
                new ProcesamientoSenales.FiltroPromedioMovil(3);

        assertEquals(10.0, f.agregar(10), 0.001);
        assertEquals(15.0, f.agregar(20), 0.001);      // (10+20)/2
        assertEquals(20.0, f.agregar(30), 0.001);      // (10+20+30)/3
        assertEquals(36.67, f.agregar(60), 0.01);      // (60+20+30)/3
        assertEquals(3, f.muestras());
    }

    @Test
    @DisplayName("Filtro antirrebote exige N muestras consecutivas para cambiar")
    void filtroAntirrebote() {
        ProcesamientoSenales.FiltroAntirrebote f =
                new ProcesamientoSenales.FiltroAntirrebote(3);

        assertFalse(f.actualizar(true), "1ª muestra: aún no cambia");
        assertFalse(f.actualizar(true), "2ª muestra: aún no cambia");
        assertTrue(f.actualizar(true), "3ª muestra consecutiva: cambia");

        // Rebote: un solo pulso falso no debe mover el nivel
        assertTrue(f.actualizar(false), "rebote de 1 muestra rechazado");
        assertTrue(f.actualizar(true), "vuelve al nivel alto estable");
        assertTrue(f.getNivel());
    }

    @Test
    @DisplayName("La ventana del promedio móvil debe ser positiva")
    void ventanaInvalida() {
        org.junit.jupiter.api.Assertions.assertThrows(IllegalArgumentException.class,
                () -> new ProcesamientoSenales.FiltroPromedioMovil(0));
    }
}
