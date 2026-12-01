package simulador.ui.circuito;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.input.Dragboard;
import javafx.scene.input.KeyCode;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;

/**
 * Lienzo interactivo del editor de circuitos (estilo Wokwi/Tinkercad).
 *
 * <p>Interacciones:</p>
 * <ul>
 *   <li><b>Colocar</b>: se activa un modo de colocación desde {@link Paleta};
 *       el siguiente clic sobre el lienzo deja allí el componente
 *       (con previsualización bajo el cursor);</li>
 *   <li><b>Cablear</b>: clic en un terminal y clic en otro terminal
 *       (pin del micro o de otro componente) → se crea el cable;</li>
 *   <li><b>Mover</b>: arrastrar un componente lo desplaza;</li>
 *   <li><b>Seleccionar</b>: clic sobre un componente o un cable;</li>
 *   <li><b>Eliminar</b>: tecla <b>Supr</b> / clic derecho sobre el
 *       seleccionado / menú contextual "Eliminar";</li>
 *   <li><b>Zoom</b>: rueda del ratón (50 %–200 %) y botones +/−;</li>
 *   <li><b>Cancelar</b>: clic derecho o Esc durante un cable/colocación.</li>
 * </ul>
 *
 * <p>Esta clase es de vista: delega el modelo en {@link Circuito} y el
 * dibujo en {@link DibujanteCircuito}.</p>
 */
public class Lienzo extends Canvas {

    /** Separación mínima para considerar que se hace clic en un terminal. */
    private static final double RADIO_TERMINAL = 8;

    private final Circuito circuito;
    private final DibujanteCircuito dibujante;

    private double escala = 1.0;
    private Terminal origenCable;          // terminal desde el que se traza
    private TipoComponente tipoColocacion; // componente pendiente de colocar
    private Componente arrastrando;        // componente que se arrastra
    private double arrastreDx;
    private double arrastreDy;
    private double pxRaton = -1;           // última posición (previsualización)
    private double pyRaton = -1;

    /** Se invoca tras cada cambio relevante (para repintar y avisar). */
    private Runnable onCambio = () -> { };

    public Lienzo(Circuito circuito) {
        super(960, 640);
        this.circuito = circuito;
        this.dibujante = new DibujanteCircuito(circuito);
        pintar();

        setOnMousePressed(this::alPulsar);
        setOnMouseDragged(this::alArrastrar);
        setOnMouseReleased(this::alSoltar);
        setOnMouseMoved(this::alMover);
        setOnScroll(this::alRodar);
        setOnKeyPressed(this::alTecla);

        // Arrastre desde la paleta (drag & drop)
        setOnDragOver(e -> {
            if (e.getDragboard().hasString()) {
                e.acceptTransferModes(javafx.scene.input.TransferMode.COPY);
            }
            e.consume();
        });
        setOnDragDropped(e -> {
            Dragboard db = e.getDragboard();
            boolean exito = false;
            if (db.hasString()) {
                try {
                    TipoComponente tipo = TipoComponente.valueOf(db.getString());
                    double lx = e.getX() / escala;
                    double ly = e.getY() / escala;
                    Componente nuevo = circuito.crear(tipo,
                            lx - tipo.getAncho() / 2, ly - tipo.getAlto() / 2);
                    seleccionarSolo(nuevo);
                    avisarCambio();
                    pintar();
                    exito = true;
                } catch (IllegalArgumentException ignorado) {
                    // cadena no reconocida: no se coloca nada
                }
            }
            e.setDropCompleted(exito);
            e.consume();
        });
    }

    public void setOnCambio(Runnable onCambio) {
        this.onCambio = onCambio;
    }

    public Circuito getCircuito() {
        return circuito;
    }

    public double getEscala() {
        return escala;
    }

    /** Activa el modo de colocación del tipo dado (null lo desactiva). */
    public void activarColocacion(TipoComponente tipo) {
        this.tipoColocacion = tipo;
        this.origenCable = null;
        pintar();
    }

    public TipoComponente getTipoColocacion() {
        return tipoColocacion;
    }

    /** Zoom manual (botones +/− de la barra). */
    public void ampliar() {
        escala = Math.min(2.0, escala + 0.1);
        actualizarTamano();
    }

    public void reducir() {
        escala = Math.max(0.5, escala - 0.1);
        actualizarTamano();
    }

    public void zoomAl100() {
        escala = 1.0;
        actualizarTamano();
    }

    private void actualizarTamano() {
        setWidth(960 * escala);
        setHeight(640 * escala);
        pintar();
        onCambio.run();
    }

    /** Repinta el circuito completo. */
    public void pintar() {
        GraphicsContext g = getGraphicsContext2D();
        g.save();
        g.setTransform(escala, 0, 0, escala, 0, 0);
        dibujante.dibujar(g, 960, 640, origenCable, pxRaton, pyRaton);
        // Previsualización del componente en modo colocación
        if (tipoColocacion != null && pxRaton >= 0) {
            g.setGlobalAlpha(0.5);
            Componente fantasma = new Componente(tipoColocacion, 0,
                    pxRaton - tipoColocacion.getAncho() / 2,
                    pyRaton - tipoColocacion.getAlto() / 2);
            dibujarFantasma(g, fantasma);
            g.setGlobalAlpha(1);
        }
        g.restore();
    }

    /** Dibuja un componentefeinde sin tocar el modelo (sólo su forma). */
    private void dibujarFantasma(GraphicsContext g, Componente fantasma) {
        // Reutilizamos el dibujante dibujando sobre un circuito temporal no:
        // para no complicar, pintamos una caja simple con el nombre.
        g.setFill(javafx.scene.paint.Color.web("#3A3A3E"));
        g.fillRoundRect(fantasma.getX(), fantasma.getY(),
                fantasma.getAncho(), fantasma.getAlto(), 6, 6);
        g.setStroke(javafx.scene.paint.Color.web("#E5C07B"));
        g.setLineWidth(1.5);
        g.strokeRoundRect(fantasma.getX(), fantasma.getY(),
                fantasma.getAncho(), fantasma.getAlto(), 6, 6);
        g.setFill(javafx.scene.paint.Color.WHITE);
        g.setFont(javafx.scene.text.Font.font("Segoe UI", 11));
        g.setTextAlign(javafx.scene.text.TextAlignment.CENTER);
        g.fillText(fantasma.getNombreCorto(),
                fantasma.getX() + fantasma.getAncho() / 2,
                fantasma.getY() + fantasma.getAlto() / 2 + 4);
    }

    // --------------------------- Conversión ratón ---------------------------

    /** Convierte coordenadas de pantalla a coordenadas lógicas del lienzo. */
    private double[] aLogicas(MouseEvent e) {
        return new double[]{e.getX() / escala, e.getY() / escala};
    }

    private Terminal terminalCerca(double lx, double ly) {
        for (Componente c : circuito.getComponentes()) {
            Terminal t = c.terminalEn(lx, ly, RADIO_TERMINAL);
            if (t != null) {
                return t;
            }
        }
        return null;
    }

    // ------------------------------ Eventos --------------------------------

    private void alPulsar(MouseEvent e) {
        double[] p = aLogicas(e);
        double lx = p[0];
        double py = p[1];

        if (e.getButton() == MouseButton.SECONDARY) {
            // Clic derecho: cancelar modo o eliminar lo seleccionado
            if (tipoColocacion != null) {
                tipoColocacion = null;
            } else if (origenCable != null) {
                origenCable = null;
            } else {
                if (circuito.eliminarSeleccionado()) {
                    avisarCambio();
                }
            }
            pintar();
            return;
        }
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }

        // 1) Modo colocación
        if (tipoColocacion != null) {
            Componente nuevo = circuito.crear(tipoColocacion,
                    lx - tipoColocacion.getAncho() / 2,
                    py - tipoColocacion.getAlto() / 2);
            tipoColocacion = null;
            seleccionarSolo(nuevo);
            avisarCambio();
            pintar();
            return;
        }

        // 2) Cablear: clic en terminal
        Terminal t = terminalCerca(lx, py);
        if (t != null) {
            if (origenCable == null) {
                origenCable = t;
            } else {
                circuito.conectar(origenCable, t);
                origenCable = null;
                avisarCambio();
            }
            pintar();
            return;
        }

        // 3) Clic en cable → seleccionar
        Cable cb = circuito.cableEn(lx, py, 5);
        if (cb != null) {
            seleccionarCable(cb);
            avisarCambio();
            pintar();
            return;
        }

        // 4) Clic en componente → seleccionar / iniciar arrastre
        Componente c = circuito.componenteEn(lx, py, 4);
        if (c != null) {
            // Doble clic: opera el componente (pulsa/cierra/ajusta)
            if (e.getClickCount() == 2 && operarComponente(c)) {
                circuito.setModificado(true);
                avisarCambio();
                pintar();
                return;
            }
            seleccionarSolo(c);
            arrastrando = c;
            arrastreDx = lx - c.getX();
            arrastreDy = py - c.getY();
            avisarCambio();
            pintar();
            return;
        }

        // 5) Clic en vacío → deseleccionar
        if (origenCable != null) {
            origenCable = null;
        }
        limpiarSeleccion();
        avisarCambio();
        pintar();
    }

    private void alArrastrar(MouseEvent e) {
        if (arrastrando == null) {
            return;
        }
        double[] p = aLogicas(e);
        arrastrando.situar(p[0] - arrastreDx, p[1] - arrastreDy);
        circuito.setModificado(true);
        pintar();
    }

    private void alSoltar(MouseEvent e) {
        if (arrastrando != null) {
            arrastrando = null;
            avisarCambio();
            pintar();
        }
    }

    private void alMover(MouseEvent e) {
        double[] p = aLogicas(e);
        boolean cambio = p[0] != pxRaton || p[1] != pyRaton;
        pxRaton = p[0];
        pyRaton = p[1];
        if (cambio && (origenCable != null || tipoColocacion != null)) {
            pintar();
        }
    }

    private void alRodar(ScrollEvent e) {
        if (e.isControlDown() || e.isMetaDown()) {
            if (e.getDeltaY() < 0) {
                reducir();
            } else {
                ampliar();
            }
            e.consume();
            return;
        }
        // Sin Ctrl: desplazamiento normal del ScrollPane contenedor
    }

    private void alTecla(javafx.scene.input.KeyEvent e) {
        if (e.getCode() == KeyCode.DELETE || e.getCode() == KeyCode.BACK_SPACE) {
            if (circuito.eliminarSeleccionado()) {
                avisarCambio();
            }
            pintar();
            e.consume();
        } else if (e.getCode() == KeyCode.ESCAPE) {
            origenCable = null;
            tipoColocacion = null;
            limpiarSeleccion();
            avisarCambio();
            pintar();
        }
    }

    // ----------------------------- Selección -------------------------------

    /**
     * Doble clic sobre un componente interactivo: alterna su estado.
     * @return {@code true} si el componente era operable
     */
    private boolean operarComponente(Componente c) {
        switch (c.getTipo()) {
            case BOTON -> {
                c.setPulsado(!c.isPulsado());
                return true;
            }
            case INTERRUPTOR -> {
                c.setCerrado(!c.isCerrado());
                return true;
            }
            case POTENCIOMETRO -> {
                // Avanza de 25 % en 25 % (0 → 0.25 → … → 1 → 0)
                double v = c.getValor() + 0.25;
                c.setValor(v > 1.0 ? 0 : v);
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private void seleccionarSolo(Componente c) {
        limpiarSeleccion();
        c.setSeleccionado(true);
    }

    private void seleccionarCable(Cable cb) {
        limpiarSeleccion();
        cb.setSeleccionado(true);
    }

    private void limpiarSeleccion() {
        for (Componente c : circuito.getComponentes()) {
            c.setSeleccionado(false);
        }
        for (Cable cb : circuito.getCables()) {
            cb.setSeleccionado(false);
        }
    }

    private void avisarCambio() {
        onCambio.run();
    }

    /** Indica si hubo cambios desde la última carga de ejemplo. */
    public boolean isModificado() {
        return circuito.isModificado();
    }
}
