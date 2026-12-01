package simulador.almacenamiento;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias del mapa de memoria ({@link AlmacenamientoDatos}).
 * Verifican las cuatro zonas del ATmega328P: registros, espacio de datos,
 * Flash y EEPROM, más el registro de periféricos mapeados.
 */
class AlmacenamientoDatosTest {

    private AlmacenamientoDatos m;

    @BeforeEach
    void setUp() {
        m = new AlmacenamientoDatos();
    }

    // ------------------------------ Registros ---------------------------------

    @Test
    @DisplayName("R0–R31 se escriben y leen enmascarados a 8 bits")
    void registrosGenerales() {
        m.escribirRegistro(0, 0x1FF);
        assertEquals(0xFF, m.leerRegistro(0), "el registro recorta a 8 bits");

        m.escribirRegistro(31, 0x5A);
        assertEquals(0x5A, m.leerRegistro(31));
    }

    @Test
    @DisplayName("Índice de registro fuera de 0–31 lanza excepción")
    void registrosFueraDeRango() {
        assertThrows(IllegalArgumentException.class, () -> m.leerRegistro(32));
        assertThrows(IllegalArgumentException.class, () -> m.escribirRegistro(-1, 0));
    }

    @Test
    @DisplayName("El espejo 0x00–0x1F apunta a los mismos registros")
    void espejoDeRegistros() {
        m.escribirRegistro(7, 0xC3);
        assertEquals(0xC3, m.leerByte(0x07), "lectura por dirección debe ver R7");

        m.escribirByte(0x1F, 0x44);
        assertEquals(0x44, m.leerRegistro(31), "escritura por dirección debe tocar R31");
    }

    // --------------------------- Espacio de datos -----------------------------

    @Test
    @DisplayName("La SRAM (0x100–0x8FF) conserva lo escrito")
    void sram() {
        m.escribirByte(AlmacenamientoDatos.DIR_INICIO_SRAM, 0xAB);
        m.escribirByte(AlmacenamientoDatos.DIR_FIN_SRAM, 0xCD);

        assertEquals(0xAB, m.leerByte(AlmacenamientoDatos.DIR_INICIO_SRAM));
        assertEquals(0xCD, m.leerByte(AlmacenamientoDatos.DIR_FIN_SRAM));
        assertEquals(0, m.leerByte(0x0101), "las demás posiciones inician en 0");
    }

    @Test
    @DisplayName("Dirección de datos fuera del espacio lanza excepción")
    void direccionesFueraDeRango() {
        assertThrows(IllegalArgumentException.class,
                () -> m.leerByte(AlmacenamientoDatos.TAM_DATOS));
        assertThrows(IllegalArgumentException.class, () -> m.escribirByte(-1, 0));
    }

    @Test
    @DisplayName("La escritura enmascara a 8 bits también en la SRAM")
    void sramEnmascara() {
        m.escribirByte(0x200, 0x1FF);
        assertEquals(0xFF, m.leerByte(0x200));
    }

    // -------------------------------- Flash ----------------------------------

    @Test
    @DisplayName("cargarPrograma escribe palabras de 16 bits en la Flash")
    void cargarPrograma() {
        int[] prog = {0x0C12, 0xE000, 0x9508};
        m.cargarPrograma(prog, 0);

        assertEquals(0x0C12, m.leerPalabra(0));
        assertEquals(0xE000, m.leerPalabra(1));
        assertEquals(0x9508, m.leerPalabra(2));
        assertEquals(0, m.leerPalabra(3));
    }

    @Test
    @DisplayName("Un programa demasiado grande para la Flash lanza excepción")
    void programaDemasiadoGrande() {
        assertThrows(IllegalArgumentException.class,
                () -> m.cargarPrograma(new int[AlmacenamientoDatos.TAM_FLASH + 1], 0));
    }

    @Test
    @DisplayName("copiaFlash devuelve sólo el rango pedido")
    void copiaFlash() {
        m.cargarPrograma(new int[]{1, 2, 3, 4, 5}, 0);

        assertArrayEquals(new int[]{2, 3, 4}, m.copiaFlash(1, 3));
        assertArrayEquals(new int[0], m.copiaFlash(AlmacenamientoDatos.TAM_FLASH, 3),
                "rango más allá de la Flash");
    }

    @Test
    @DisplayName("Dirección de palabra fuera de la Flash lanza excepción")
    void flashFueraDeRango() {
        assertThrows(IllegalArgumentException.class,
                () -> m.leerPalabra(AlmacenamientoDatos.TAM_FLASH));
    }

    // ------------------------------- EEPROM ----------------------------------

    @Test
    @DisplayName("La EEPROM es no volátil y sobrevive al reinicio")
    void eepromSobreviveAlReinicio() {
        m.escribirEeprom(0, 0x77);
        m.escribirEeprom(1023, 0x88);
        m.reiniciar();

        assertEquals(0x77, m.leerEeprom(0));
        assertEquals(0x88, m.leerEeprom(1023));
    }

    @Test
    @DisplayName("reiniciarTodo sí borra la EEPROM")
    void reiniciarTodoBorraEeprom() {
        m.escribirEeprom(5, 0x99);
        m.reiniciarTodo();

        assertEquals(0, m.leerEeprom(5));
    }

    @Test
    @DisplayName("La EEPROM tiene 1024 bytes y valida el rango")
    void eepromRango() {
        assertEquals(1024, AlmacenamientoDatos.TAM_EEPROM);
        assertThrows(IllegalArgumentException.class, () -> m.leerEeprom(1024));
        assertThrows(IllegalArgumentException.class, () -> m.escribirEeprom(-1, 0));
    }

    // ----------------------------- Periféricos --------------------------------

    @Test
    @DisplayName("Un periférico mapeado intercepta lectura y escritura")
    void perifericoMapeado() {
        final int[] valor = {0x11};
        m.registrarPeriferico(0x25, new RegistroMapeado() {
            @Override
            public int leer() {
                return valor[0];
            }

            @Override
            public void escribir(int v) {
                valor[0] = v & 0xFF;
            }
        });

        assertTrue(m.esPeriferico(0x25));
        assertEquals(0x11, m.leerByte(0x25));

        m.escribirByte(0x25, 0x2222);
        assertEquals(0x22, valor[0], "la escritura llega al periférico, no al arreglo");
    }

    @Test
    @DisplayName("No se puede mapear un periférico sobre el espejo de registros")
    void perifericoSobreRegistros() {
        assertThrows(IllegalArgumentException.class,
                () -> m.registrarPeriferico(0x05, new RegistroMapeado() {
                    @Override
                    public int leer() {
                        return 0;
                    }

                    @Override
                    public void escribir(int valor) {
                    }
                }));
    }

    @Test
    @DisplayName("reiniciar borra registros y SRAM pero conserva Flash y EEPROM")
    void reiniciarConservaPrograma() {
        m.cargarPrograma(new int[]{0x9508}, 0);
        m.escribirEeprom(1, 0x55);
        m.escribirRegistro(9, 0x77);
        m.escribirByte(0x300, 0x66);

        m.reiniciar();

        assertEquals(0, m.leerRegistro(9));
        assertEquals(0, m.leerByte(0x300));
        assertEquals(0x9508, m.leerPalabra(0), "la Flash conserva el programa");
        assertEquals(0x55, m.leerEeprom(1), "la EEPROM no se borra");
        assertFalse(m.esPeriferico(0x300));
    }

    // ------------------------- Volcado para la UI -----------------------------

    @Test
    @DisplayName("volcadoHex produce líneas con dirección y bytes en hex")
    void volcadoHex() {
        m.escribirByte(0x100, 0x41);   // 'A'
        String volcado = m.volcadoHex(0x100, 4, 4);

        assertTrue(volcado.contains("0100:"), "debe indicar la dirección: " + volcado);
        assertTrue(volcado.contains("41"), "debe mostrar el byte en hex");
        assertTrue(volcado.contains("|A"), "debe mostrar el ASCII");
    }
}
