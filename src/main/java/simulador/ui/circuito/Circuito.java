package simulador.ui.circuito;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Modelo del circuito: componentes, cables y lógica de redes (union-find).
 *
 * <p>Una <b>red</b> (net) es el conjunto de terminales unidos por cables.
 * El resolvedor {@link ResolvedorCircuito} asigna a cada red un nivel lógico
 * según la alimentación y los puertos del micro.</p>
 *
 * <p>Reglas especiales (modeladas aquí, sin JavaFX):</p>
 * <ul>
 *   <li>todos los terminales VCC forman una sola red global;</li>
 *   <li>todos los terminales GND forman una sola red global;</li>
 *   <li>un botón pulsado / interruptor cerrado une sus dos terminales
 *       (puente eléctrico);</li>
 *   <li>una resistencia conduce entre sus dos terminales (se considera
 *       cable para efectos de red).</li>
 * </ul>
 */
public final class Circuito {

    private final List<Componente> componentes = new ArrayList<>();
    private final List<Cable> cables = new ArrayList<>();
    private final List<Runnable> oyentes = new ArrayList<>();
    private boolean modificado;

    // --------------------------- Componentes -------------------------------

    /** Añade un componente (devuelve su índice). */
    public int agregar(Componente c) {
        componentes.add(c);
        modificado = true;
        notificar();
        return componentes.size() - 1;
    }

    /** Crea y añade un componente del tipo dado en (x, y). */
    public Componente crear(TipoComponente tipo, double x, double y) {
        int n = 0;
        for (Componente c : componentes) {
            if (c.getTipo() == tipo) {
                n++;
            }
        }
        Componente c = new Componente(tipo, n + 1, x, y);
        agregar(c);
        return c;
    }

    public List<Componente> getComponentes() {
        return Collections.unmodifiableList(componentes);
    }

    /** Componente en la posición dada (el último de la lista = el de arriba). */
    public Componente componenteEn(double px, double py, double margen) {
        for (int i = componentes.size() - 1; i >= 0; i--) {
            Componente c = componentes.get(i);
            if (px >= c.getX() - margen && px <= c.getX() + c.getAncho() + margen
                    && py >= c.getY() - margen && py <= c.getY() + c.getAlto() + margen) {
                return c;
            }
        }
        return null;
    }

    public Componente micro() {
        for (Componente c : componentes) {
            if (c.getTipo() == TipoComponente.MICRO) {
                return c;
            }
        }
        return null;
    }

    /** Elimina un componente y todos sus cables. */
    public void eliminar(Componente c) {
        if (c == null || c.getTipo() == TipoComponente.MICRO) {
            return; // el micro no se elimina
        }
        cables.removeIf(cb -> cb.getA().getDuenio() == c || cb.getB().getDuenio() == c);
        componentes.remove(c);
        modificado = true;
        notificar();
    }

    /** Elimina el componente seleccionado (o el cable seleccionado).
     *  @return {@code true} si algo fue eliminado */
    public boolean eliminarSeleccionado() {
        for (Cable cb : cables) {
            if (cb.isSeleccionado()) {
                cables.remove(cb);
                modificado = true;
                notificar();
                return true;
            }
        }
        for (Componente c : componentes) {
            if (c.isSeleccionado() && c.getTipo() != TipoComponente.MICRO) {
                eliminar(c);
                return true;
            }
        }
        return false;
    }

    // -------------------------------- Cables --------------------------------

    /** Crea un cable si no existe ya entre esos terminales. */
    public boolean conectar(Terminal a, Terminal b) {
        if (a == null || b == null || a == b) {
            return false;
        }
        if (a.getDuenio() == b.getDuenio() && a.getDuenio().getTipo() != TipoComponente.MICRO) {
            return false; // no cablear un componente consigo mismo
        }
        for (Cable cb : cables) {
            if (cb.une(a, b)) {
                return false;
            }
        }
        cables.add(new Cable(a, b));
        modificado = true;
        notificar();
        return true;
    }

    public List<Cable> getCables() {
        return Collections.unmodifiableList(cables);
    }

    public Cable cableEn(double px, double py, double tolerancia) {
        for (int i = cables.size() - 1; i >= 0; i--) {
            if (cables.get(i).contiene(px, py, tolerancia)) {
                return cables.get(i);
            }
        }
        return null;
    }

    public void eliminarCable(Cable cb) {
        if (cables.remove(cb)) {
            modificado = true;
            notificar();
        }
    }

    /** Borra todos los cables y componentes excepto el micro. */
    public void limpiar() {
        cables.clear();
        componentes.removeIf(c -> c.getTipo() != TipoComponente.MICRO);
        modificado = false;
        notificar();
    }

    // ------------------------------- Redes ---------------------------------

    /** Union-find sobre los terminales del circuito. */
    static final class Redes {
        private final List<Terminal> nodos = new ArrayList<>();

        void incluir(Terminal t) {
            if (!nodos.contains(t)) {
                nodos.add(t);
            }
        }

        Terminal raiz(Terminal t) {
            Terminal r = t;
            while (r.getRaiz() != r) {
                r = r.getRaiz();
            }
            // compresión
            Terminal actual = t;
            while (actual.getRaiz() != actual) {
                Terminal sig = actual.getRaiz();
                actual.setRaiz(r);
                actual = sig;
            }
            return r;
        }

        void unir(Terminal a, Terminal b) {
            incluir(a);
            incluir(b);
            raiz(a).setRaiz(raiz(b));
        }

        List<Terminal> nodos() {
            return nodos;
        }
    }

    /**
     * Calcula las redes eléctricas actuales: cables + raíles VCC/GND +
     * puentes de botones/interuptores + conductancia de resistencias.
     */
    public Redes calcularRedes() {
        Redes redes = new Redes();
        for (Componente c : componentes) {
            for (Terminal t : c.getTerminales()) {
                t.setRaiz(t);
                redes.incluir(t);
            }
        }
        // Cables
        for (Cable cb : cables) {
            redes.unir(cb.getA(), cb.getB());
        }
        // Raíles globales de alimentación
        Terminal vcc = null;
        Terminal gnd = null;
        for (Componente c : componentes) {
            for (Terminal t : c.getTerminales()) {
                if (t.esVcc()) {
                    if (vcc == null) {
                        vcc = t;
                    } else {
                        redes.unir(vcc, t);
                    }
                } else if (t.esGnd()) {
                    if (gnd == null) {
                        gnd = t;
                    } else {
                        redes.unir(gnd, t);
                    }
                }
            }
        }
        // Puentes: botón pulsado, interruptor cerrado, resistencia conduce
        for (Componente c : componentes) {
            boolean puente = switch (c.getTipo()) {
                case BOTON -> c.isPulsado();
                case INTERRUPTOR -> c.isCerrado();
                case RESISTENCIA -> true;
                default -> false;
            };
            if (puente && c.getTerminales().size() >= 2) {
                redes.unir(c.getTerminales().get(0), c.getTerminales().get(1));
            }
        }
        return redes;
    }

    /** Cantidad de cambios pendientes de guardar/modificados. */
    public boolean isModificado() {
        return modificado;
    }

    public void setModificado(boolean modificado) {
        this.modificado = modificado;
    }

    // --------------------------- Observadores -------------------------------

    /** Registra un callback que se invoca ante cada cambio del circuito. */
    public void agregarOyente(Runnable r) {
        oyentes.add(r);
    }

    public void notificar() {
        for (Runnable r : oyentes) {
            r.run();
        }
    }
}
