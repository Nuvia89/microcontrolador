package simulador.almacenamiento;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Unidad de almacenamiento del microcontrolador simulado (ATmega328P).
 *
 * Contiene los cuatro espacios de memoria del AVR:
 *
 *  1. Registros de propósito general R0–R31 (8 bits), espejados en el espacio de datos
 *     en las direcciones 0x0000–0x001F (igual que en el AVR real).
 *  2. Espacio de datos (SRAM + registros de E/S): 0x0000–0x08FF.
 *       - 0x0000–0x001F : espejo de R0–R31
 *       - 0x0020–0x005F : registros de E/S (accesibles con IN/OUT; p. ej. PORTB = 0x25)
 *       - 0x0060–0x00FF : E/S extendida (ADC, Timer0, interrupciones; p. ej. ADCL = 0x78)
 *       - 0x0100–0x08FF : SRAM (2 KB); el puntero de pila inicia en 0x8FF
 *  3. Memoria de programa (Flash): 16 384 palabras de 16 bits (32 KB).
 *  4. EEPROM: 1024 bytes no volátiles.
 *
 * Los registros de periférico no se guardan en un arreglo plano: cada periférico se
 * registra mediante {@link RegistroMapeado} y el acceso (leer/escribir) se delega a él.
 */
public class AlmacenamientoDatos {

    // ----------------------------- Constantes de mapa -----------------------------
    public static final int NUM_REGISTROS = 32;
    public static final int DIR_FIN_REGISTROS = 0x1F;      // espejo de R0–R31
    public static final int DIR_INICIO_IO = 0x20;          // registros de E/S
    public static final int DIR_FIN_IO_EXTENDIDA = 0xFF;   // fin de E/S extendida
    public static final int DIR_INICIO_SRAM = 0x100;
    public static final int DIR_FIN_SRAM = 0x8FF;          // 0x8FF - 0x100 + 1 = 2048 bytes
    public static final int TAM_DATOS = 0x900;             // 2304 bytes en total
    public static final int TAM_EEPROM = 1024;
    public static final int TAM_FLASH = 16384;             // palabras de 16 bits (32 KB)
    public static final int SP_INICIAL = 0x8FF;            // tope de la SRAM

    // Registros especiales (direcciones de espacio de datos)
    public static final int DIR_SREG = 0x5F;
    public static final int DIR_SPL = 0x5D;
    public static final int DIR_SPH = 0x5E;

    // ------------------------------ Estado interno -------------------------------
    private final int[] registros = new int[NUM_REGISTROS];
    private final byte[] datos = new byte[TAM_DATOS];
    private final int[] flash = new int[TAM_FLASH];
    private final byte[] eeprom = new byte[TAM_EEPROM];
    private final Map<Integer, RegistroMapeado> perifericos = new HashMap<>();

    public AlmacenamientoDatos() {
        reiniciar();
    }

    // --------------------------- Registros generales ----------------------------
    public int leerRegistro(int r) {
        validarRegistro(r);
        return registros[r] & 0xFF;
    }

    public void escribirRegistro(int r, int valor) {
        validarRegistro(r);
        registros[r] = valor & 0xFF;
    }

    /** Copia de los 32 registros, para el panel de depuración. */
    public int[] copiaRegistros() {
        return registros.clone();
    }

    // ------------------------------ Espacio de datos ----------------------------
    /** Lee un byte del espacio de datos (registros, E/S o SRAM). */
    public int leerByte(int dir) {
        validarDireccionDatos(dir);
        if (dir <= DIR_FIN_REGISTROS) {
            return registros[dir] & 0xFF;                  // espejo de R0–R31
        }
        RegistroMapeado p = perifericos.get(dir);
        if (p != null) {
            return p.leer() & 0xFF;                        // registro de periférico
        }
        return datos[dir] & 0xFF;                          // SRAM o E/S no modelada
    }

    /** Escribe un byte en el espacio de datos. */
    public void escribirByte(int dir, int valor) {
        validarDireccionDatos(dir);
        int v = valor & 0xFF;
        if (dir <= DIR_FIN_REGISTROS) {
            registros[dir] = v;
            return;
        }
        RegistroMapeado p = perifericos.get(dir);
        if (p != null) {
            p.escribir(v);
            return;
        }
        datos[dir] = (byte) v;
    }

    /** Asocia un registro de periférico a una dirección del espacio de datos. */
    public void registrarPeriferico(int dir, RegistroMapeado registro) {
        validarDireccionDatos(dir);
        if (dir <= DIR_FIN_REGISTROS) {
            throw new IllegalArgumentException(
                    "No se puede mapear un periférico sobre el espejo de registros: " + Hex(dir, 4));
        }
        perifericos.put(dir, registro);
    }

    /** ¿La dirección corresponde a un periférico modelado? */
    public boolean esPeriferico(int dir) {
        return perifericos.containsKey(dir);
    }

    // --------------------------------- Flash ----------------------------------
    /** Lee una palabra (16 bits) de la memoria de programa. */
    public int leerPalabra(int dirPalabra) {
        validarDireccionFlash(dirPalabra);
        return flash[dirPalabra] & 0xFFFF;
    }

    public void escribirPalabra(int dirPalabra, int palabra) {
        validarDireccionFlash(dirPalabra);
        flash[dirPalabra] = palabra & 0xFFFF;
    }

    /** Carga un programa ensamblado en la Flash a partir de una dirección de palabra. */
    public void cargarPrograma(int[] palabras, int destino) {
        if (destino < 0 || destino + palabras.length > TAM_FLASH) {
            throw new IllegalArgumentException("El programa no cabe en la Flash");
        }
        System.arraycopy(palabras, 0, flash, destino, palabras.length);
    }

    /** Copia de una zona de la Flash (para listar el programa). */
    public int[] copiaFlash(int desde, int cantidad) {
        int fin = Math.min(TAM_FLASH, desde + cantidad);
        if (desde < 0 || desde >= fin) {
            return new int[0];
        }
        return Arrays.copyOfRange(flash, desde, fin);
    }

    // -------------------------------- EEPROM ----------------------------------
    public int leerEeprom(int dir) {
        validarDireccionEeprom(dir);
        return eeprom[dir] & 0xFF;
    }

    public void escribirEeprom(int dir, int valor) {
        validarDireccionEeprom(dir);
        eeprom[dir] = (byte) (valor & 0xFF);
    }

    public int[] copiaEeprom() {
        int[] copia = new int[eeprom.length];
        for (int i = 0; i < eeprom.length; i++) {
            copia[i] = eeprom[i] & 0xFF;
        }
        return copia;
    }

    // --------------------------------- Reset ----------------------------------
    /**
     * Reinicio del procesador: borra registros, SRAM y la E/S que no está modelada.
     * La Flash (el programa) y la EEPROM (no volátil) se conservan.
     */
    public void reiniciar() {
        Arrays.fill(registros, 0);
        Arrays.fill(datos, (byte) 0);
        // Los periféricos se reinician desde su propio módulo (PuertosEntradaSalida).
    }

    /** Reinicio total: además borra la EEPROM. */
    public void reiniciarTodo() {
        reiniciar();
        Arrays.fill(eeprom, (byte) 0);
    }

    // --------------------------- Volcados para la UI ---------------------------
    /** Volcado hexadecimal del espacio de datos (para el panel de memoria). */
    public String volcadoHex(int dirInicial, int cantidad, int porLinea) {
        StringBuilder sb = new StringBuilder();
        int dir = dirInicial;
        int fin = dirInicial + cantidad;
        while (dir < fin) {
            sb.append(Hex(dir, 4)).append(':');
            StringBuilder ascii = new StringBuilder();
            for (int i = 0; i < porLinea; i++) {
                if (dir + i < fin) {
                    int b = leerByte(dir + i);
                    sb.append(' ').append(Hex(b, 2));
                    ascii.append(b >= 32 && b < 127 ? (char) b : '.');
                } else {
                    sb.append("   ");
                    ascii.append(' ');
                }
            }
            sb.append("  |").append(ascii).append("|\n");
            dir += porLinea;
        }
        return sb.toString();
    }

    // ------------------------------- Validaciones ------------------------------
    private void validarRegistro(int r) {
        if (r < 0 || r >= NUM_REGISTROS) {
            throw new IllegalArgumentException("Registro inválido: R" + r + " (se esperaba R0–R31)");
        }
    }

    private void validarDireccionDatos(int dir) {
        if (dir < 0 || dir >= TAM_DATOS) {
            throw new IllegalArgumentException(
                    "Dirección fuera del espacio de datos: " + Hex(dir, 4) + " (rango 0x0000–0x08FF)");
        }
    }

    private void validarDireccionFlash(int dir) {
        if (dir < 0 || dir >= TAM_FLASH) {
            throw new IllegalArgumentException(
                    "Dirección fuera de la Flash: " + Hex(dir, 4) + " (palabras 0x0000–0x3FFF)");
        }
    }

    private void validarDireccionEeprom(int dir) {
        if (dir < 0 || dir >= TAM_EEPROM) {
            throw new IllegalArgumentException(
                    "Dirección fuera de la EEPROM: " + Hex(dir, 4) + " (0x000–0x3FF)");
        }
    }

    private static String Hex(int v, int digitos) {
        String s = Integer.toHexString(v & 0xFFFFFFFF).toUpperCase();
        while (s.length() < digitos) {
            s = "0" + s;
        }
        return "0x" + s.substring(Math.max(0, s.length() - digitos));
    }
}
