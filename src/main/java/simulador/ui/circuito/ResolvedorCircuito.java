package simulador.ui.circuito;

import simulador.puertos.PuertosEntradaSalida;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Resuelve el circuito: calcula el nivel lógico de cada red y lo aplica
 * tanto al microcontrolador (señales externas / analógicas) como al estado
 * de cada componente (LED encendido, dígito del display, etiquetas…).
 *
 * <p>Reglas eléctricas implementadas:</p>
 * <ul>
 *   <li>red que toca VCC = ALTO; red que toca GND = BAJO; si toca ambas →
 *       cortocircuito (BAJO + advertencia);</li>
 *   <li>un pin del micro en modo <b>salida</b> (DDR=1) manda su nivel
 *       (PORTx) sobre la red a la que está cableado;</li>
 *   <li>dos fuentes en conflicto → la red queda en BAJO y se avisa;</li>
 *   <li>un pin en modo <b>entrada</b> (DDR=0) recibe el nivel de su red con
 *       {@code escribirSenalExterna} (también FLOTANTE, para limpiar la
 *       última señal cuando se desconecta un cable);</li>
 *   <li>el cursor del potenciómetro escribe la señal analógica del canal
 *       ADC correspondiente a PCn;</li>
 *   <li>si falta alimentación (LED sin fuente, botón sin lado a GND/VCC,
 *       display sin COM…) el componente no funciona y se avisa en la
 *       consola.</li>
 * </ul>
 */
public final class ResolvedorCircuito {

    /** Nivel flotante (sin fuente). */
    public static final int FLOTANTE = -1;
    /** Nivel bajo (0 V). */
    public static final int BAJO = 0;
    /** Nivel alto (5 V). */
    public static final int ALTO = 1;

    private final Circuito circuito;
    private final PuertosEntradaSalida puertos;
    private final List<String> advertencias = new ArrayList<>();

    /** Redes de la última resolución. */
    private Circuito.Redes redes;

    /**
     * Por red (terminal raíz): [0] = toca VCC, [1] = toca GND.
     * Se calcula en cada resolución y lo usan las etiquetas y avisos.
     */
    private Map<Terminal, boolean[]> alimentacionDeRed = new HashMap<>();

    public ResolvedorCircuito(Circuito circuito, PuertosEntradaSalida puertos) {
        this.circuito = circuito;
        this.puertos = puertos;
    }

    /** Advertencias generadas en la última resolución (para la consola). */
    public List<String> getAdvertencias() {
        return advertencias;
    }

    /**
     * Resuelve todo el circuito. Debe llamarse tras cada cambio de
     * componente, cable, puerto o paso de la CPU.
     */
    public void resolver() {
        advertencias.clear();
        redes = circuito.calcularRedes();

        // ---- 1. ¿Qué red toca VCC / GND? -----------------------------------
        alimentacionDeRed = new HashMap<>();
        for (Terminal t : redes.nodos()) {
            Terminal raiz = redes.raiz(t);
            boolean[] f = alimentacionDeRed.computeIfAbsent(raiz, k -> new boolean[2]);
            if (t.esVcc()) {
                f[0] = true;
            }
            if (t.esGnd()) {
                f[1] = true;
            }
        }
        boolean cortoVccGnd = false;
        for (Map.Entry<Terminal, boolean[]> e : alimentacionDeRed.entrySet()) {
            boolean[] f = e.getValue();
            if (f[0] && f[1]) {
                e.getKey().setNivel(BAJO);
                cortoVccGnd = true;
            } else if (f[0]) {
                e.getKey().setNivel(ALTO);
            } else if (f[1]) {
                e.getKey().setNivel(BAJO);
            } else {
                e.getKey().setNivel(FLOTANTE);
            }
        }
        if (cortoVccGnd) {
            advertencias.add("CORTOCIRCUITO: una red une VCC (5 V) con GND.");
        }

        // ---- 2. Los pines del micro en salida imponen su nivel -------------
        Componente micro = circuito.micro();
        if (micro != null) {
            for (Terminal pin : micro.getTerminales()) {
                if (!pin.esPinMcu() || !puertos.esSalida(pin.getPuerto(), pin.getBit())) {
                    continue;
                }
                int nivelSalida = (puertos.leerLatch(pin.getPuerto()) >> pin.getBit()) & 1;
                Terminal raiz = redes.raiz(pin);
                boolean[] f = alimentacionDeRed.get(raiz);
                if (f != null && f[0]) {
                    if (nivelSalida == BAJO) {
                        advertencias.add("CONFLICTO: pin " + pin.getNombre()
                                + " en salida BAJO sobre la red VCC (5 V).");
                    }
                    continue;
                }
                if (f != null && f[1]) {
                    if (nivelSalida == ALTO) {
                        advertencias.add("CONFLICTO: pin " + pin.getNombre()
                                + " en salida ALTO sobre la red GND (cortocircuito).");
                    }
                    continue;
                }
                if (raiz.getNivel() == FLOTANTE) {
                    raiz.setNivel(nivelSalida);
                } else if (raiz.getNivel() != nivelSalida) {
                    raiz.setNivel(BAJO);
                    advertencias.add("CONFLICTO en la red de " + pin.getNombre()
                            + ": dos fuentes con niveles distintos -> BAJO.");
                }
            }
        }

        // ---- 3. Nivel de cada terminal (para dibujar los cables) -----------
        for (Componente c : circuito.getComponentes()) {
            for (Terminal t : c.getTerminales()) {
                t.setNivel(redes.raiz(t).getNivel());
            }
        }

        // ---- 4. Entradas del micro reciben el nivel de su red -------------
        if (micro != null) {
            for (Terminal pin : micro.getTerminales()) {
                if (!pin.esPinMcu()) {
                    continue;
                }
                if (puertos.esSalida(pin.getPuerto(), pin.getBit())) {
                    continue; // las salidas no se escriben desde fuera
                }
                puertos.escribirSenalExterna(pin.getPuerto(), pin.getBit(),
                        pin.getNivel());
            }
        }

        // ---- 5. Componentes: estado, etiquetas y advertencias --------------
        for (Componente c : circuito.getComponentes()) {
            switch (c.getTipo()) {
                case LED -> resolverLed(c);
                case DISPLAY -> resolverDisplay(c);
                case POTENCIOMETRO -> resolverPot(c);
                case BOTON, INTERRUPTOR -> resolverConmutador(c);
                case RESISTENCIA, VCC, GND -> etiquetar(c);
                case MICRO -> { /* sin estado dinámico */ }
            }
        }
    }

    // ------------------------------ Componentes -----------------------------

    /** LED: enciende si ánodo en ALTO y cátodo en BAJO. Avisa si falta red. */
    private void resolverLed(Componente c) {
        Terminal anodo = c.terminal("A");
        Terminal catodo = c.terminal("K");
        boolean encendido = anodo != null && catodo != null
                && anodo.getNivel() == ALTO && catodo.getNivel() == BAJO;
        c.setEncendido(encendido);

        if (anodo == null || anodo.getNivel() == FLOTANTE) {
            avisarFalta("LED " + c.getIndice(),
                    "el ÁNODO no tiene fuente (cónectalo a un pin en salida 1 o a VCC).");
        }
        if (catodo == null || catodo.getNivel() == FLOTANTE) {
            avisarFalta("LED " + c.getIndice(), "el CÁTODO no está en GND.");
        }
        etiquetar(c);
    }

    /** Display de 7 seg con decodificador hex: D0..D3 + COM a GND. */
    private void resolverDisplay(Componente c) {
        Terminal com = c.terminal("COM");
        if (com == null || com.getNivel() == FLOTANTE) {
            c.setDigito(-1);
            avisarFalta("DISPLAY " + c.getIndice(), "el terminal COM no está en GND.");
            etiquetar(c);
            return;
        }
        int digito = 0;
        boolean hayFuente = false;
        String[] pines = {"D0", "D1", "D2", "D3"};
        for (int i = 0; i < pines.length; i++) {
            Terminal t = c.terminal(pines[i]);
            int nivel = t == null ? FLOTANTE : t.getNivel();
            if (nivel == ALTO) {
                digito |= (1 << i);
                hayFuente = true;
            } else if (nivel == BAJO) {
                hayFuente = true;
            }
        }
        c.setDigito(hayFuente ? digito : -1);
        if (!hayFuente) {
            avisarFalta("DISPLAY " + c.getIndice(),
                    "ningún terminal D0..D3 tiene señal (cónectalos a pines del micro).");
        }
        etiquetar(c);
    }

    /** Potenciómetro: escribe la señal analógica del canal ADC de PCn. */
    private void resolverPot(Componente c) {
        Terminal w = c.terminal("W");
        Terminal vcc = c.terminal("VCC");
        Terminal gnd = c.terminal("GND");
        if (w == null) {
            return;
        }
        boolean alimentado = vcc != null && vcc.getNivel() == ALTO
                && gnd != null && gnd.getNivel() == BAJO;
        if (alimentado) {
            int canal = canalAdcDe(w);
            if (canal >= 0) {
                puertos.escribirSenalAnalogica(canal, (int) Math.round(c.getValor() * 1023));
            }
        } else {
            avisarFalta("POT " + c.getIndice(),
                    "falta alimentacion (sus terminales VCC y GND deben estar cableados).");
        }
        etiquetar(c);
    }

    /** Botón / interruptor: un lado debe llegar a GND (o VCC) y el otro al pin. */
    private void resolverConmutador(Componente c) {
        if (c.getTerminales().size() < 2) {
            return;
        }
        Terminal t1 = c.getTerminales().get(0);
        Terminal t2 = c.getTerminales().get(1);
        boolean t1Alim = enAlimentacion(t1);
        boolean t2Alim = enAlimentacion(t2);
        if (!t1Alim && !t2Alim) {
            avisarFalta(c.getNombreCorto(),
                    "un terminal debe ir a GND (o VCC) y el otro al pin del micro.");
        }
        etiquetar(c);
    }

    // ------------------------------- Auxiliares ----------------------------

    /** ¿La red del terminal toca VCC o GND? */
    private boolean enAlimentacion(Terminal t) {
        boolean[] f = alimentacionDeRed.get(redes.raiz(t));
        return f != null && (f[0] || f[1]);
    }

    /** Canal ADC (0–7) al que está cableado el cursor: PC0=0 … PC5=5. */
    private int canalAdcDe(Terminal w) {
        Componente micro = circuito.micro();
        if (micro == null) {
            return -1;
        }
        Terminal raiz = redes.raiz(w);
        for (Terminal pin : micro.getTerminales()) {
            if (pin.esPinMcu() && pin.getPuerto() == 1 && redes.raiz(pin) == raiz) {
                return pin.getBit(); // PC0..PC5 -> canal 0..5
            }
        }
        return -1;
    }

    /**
     * Etiqueta de conexión del componente. Prefiere el nombre del pin del
     * micro al que llega; si no, indica VCC/GND; si no, "sin cable".
     */
    private void etiquetar(Componente c) {
        if (c.getTipo() == TipoComponente.VCC) {
            c.setConexion("raíl +5 V");
            return;
        }
        if (c.getTipo() == TipoComponente.GND) {
            c.setConexion("raíl GND");
            return;
        }
        Componente micro = circuito.micro();
        // 1) ¿algún terminal llega a un pin del micro?
        if (micro != null) {
            for (Terminal t : c.getTerminales()) {
                Terminal raiz = redes.raiz(t);
                for (Terminal pin : micro.getTerminales()) {
                    if (pin.esPinMcu() && redes.raiz(pin) == raiz) {
                        c.setConexion("→ " + pin.getNombre());
                        return;
                    }
                }
            }
        }
        // 2) ¿llega a VCC o GND?
        for (Terminal t : c.getTerminales()) {
            boolean[] f = alimentacionDeRed.get(redes.raiz(t));
            if (f != null && f[0]) {
                c.setConexion("→ VCC 5V");
                return;
            }
            if (f != null && f[1]) {
                c.setConexion("→ GND");
                return;
            }
        }
        // 3) nada
        c.setConexion("sin cable");
    }

    private void avisarFalta(String quien, String motivo) {
        String msg = "ADVERTENCIA: " + quien + " no funciona: " + motivo;
        if (!advertencias.contains(msg)) {
            advertencias.add(msg);
        }
    }
}
