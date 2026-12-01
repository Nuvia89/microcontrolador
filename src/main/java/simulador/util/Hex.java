package simulador.util;

/**
 * Utilidades de formato hexadecimal / binario.
 * Se usa en la consola, en el panel de memoria y en el logger de ejecución.
 */
public final class Hex {

    private Hex() {
        // Clase de utilidad: no se instancia.
    }

    /** Devuelve el valor en hexadecimal con el número de dígitos indicado (ej. 0x0A). */
    public static String a(int valor, int digitos) {
        String s = Integer.toHexString(valor & 0xFFFFFFFF).toUpperCase();
        while (s.length() < digitos) {
            s = "0" + s;
        }
        if (s.length() > digitos) {
            s = s.substring(s.length() - digitos);
        }
        return "0x" + s;
    }

    /** Devuelve el valor en binario con el número de bits indicado (ej. 00100000). */
    public static String binario(int valor, int bits) {
        String s = Integer.toBinaryString(valor & 0xFFFFFFFF);
        while (s.length() < bits) {
            s = "0" + s;
        }
        if (s.length() > bits) {
            s = s.substring(s.length() - bits);
        }
        return s;
    }

    /** Devuelve los 8 bits de un byte separados por espacios (para el panel de puertos). */
    public static String bitsDeByte(int valor) {
        StringBuilder sb = new StringBuilder();
        for (int b = 7; b >= 0; b--) {
            sb.append(((valor >> b) & 1) == 1 ? '1' : '0');
            if (b == 4) {
                sb.append(' ');
            }
        }
        return sb.toString();
    }
}
