package simulador.ui;

import javafx.animation.AnimationTimer;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import simulador.controlador.Controlador;
import simulador.controlador.PasoEjecucion;
import simulador.cpu.Ensamblador;
import simulador.cpu.ErrorEnsamblaje;
import simulador.cpu.ResultadoEnsamblaje;
import simulador.puertos.ObservadorPuertos;
import simulador.ui.circuito.Circuito;
import simulador.ui.circuito.CircuitosEjemplo;
import simulador.ui.circuito.Lienzo;
import simulador.ui.circuito.Paleta;
import simulador.ui.circuito.ResolvedorCircuito;
import simulador.ui.circuito.TipoComponente;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Ventana principal del simulador (Práctica 3). Tema oscuro, un solo CSS.
 *
 * <p>Cuatro columnas: <b>Paleta</b> de componentes · <b>editor</b> de
 * ensamblador + errores · <b>lienzo</b> del circuito interactivo (zoom y
 * scroll) · <b>panel de depuración</b>. Abajo la consola de ejecución con
 * las advertencias de alimentación.</p>
 *
 * <p>Botones: <b>Ensamblar</b>, <b>Ejecutar</b>, <b>Pausar</b>,
 * <b>Paso a paso</b>, <b>Reiniciar</b>, <b>Limpiar consola</b> y un
 * <b>ComboBox de ejemplos</b> que carga el .asm <i>y</i> coloca su circuito
 * (preguntando antes si el lienzo tiene cambios).</p>
 */
public class AplicacionPrincipal extends Application {

    private static final String PROGRAMA_INICIAL = """
            ; Parpadeo: enciende y apaga un LED en PB0
                    LDI  r16, 0x01
                    SBI  DDRB, 0
            ciclo:  OUT  PORTB, r16
                    LDI  r17, 0x00
                    OUT  PORTB, r17
                    RJMP ciclo
            """;

    /** Ejemplos: nombre visible → archivo en /ejemplos. */
    private static final Map<String, String> EJEMPLOS = new LinkedHashMap<>();

    static {
        EJEMPLOS.put("Parpadeo (LED PB0)", "parpadeo");
        EJEMPLOS.put("Botón (PD2 → LED PB1)", "boton");
        EJEMPLOS.put("Contador binario (PB0-PB3)", "contador");
        EJEMPLOS.put("Semáforo (3 LEDs PB0-PB2)", "semaforo");
        EJEMPLOS.put("Contador 1-9 (display 7 seg)", "display");
        EJEMPLOS.put("Suma (sin E/S)", "suma");
        EJEMPLOS.put("Potenciómetro (ADC2)", "potenciometro");
        EJEMPLOS.put("Interrupción INT0", "interrupcion");
    }

    private final Controlador controlador = new Controlador();
    private final Ensamblador ensamblador = new Ensamblador();

    private TextArea editor;
    private TextArea consola;
    private ListView<String> errores;
    private PanelDepuracion depuracion;
    private Label barraEstado;
    private Label etiquetaPrograma;
    private Label pistaCableado;

    // Circuito interactivo
    private final Circuito circuito = new Circuito();
    private ResolvedorCircuito resolvedor;
    private Lienzo lienzo;
    private ComboBox<String> comboEjemplos;

    private ResultadoEnsamblaje ultimoEnsamblaje;
    private boolean hayProgramaCargado = false;

    /** Archivo del ejemplo cargado actualmente (clave de {@link #EJEMPLOS}). */
    private String ejemploActual = "parpadeo";

    /** Evita bucles: resolver() escribe señales que disparan el observador. */
    private boolean resolviendo = false;
    /** Advertencias ya mostradas en la consola (no se repiten). */
    private final Set<String> advertenciasMostradas = new HashSet<>();

    // Ciclo continuo de ejecución (Ejecutar/Pausar)
    private AnimationTimer reloj;
    private boolean ejecutando = false;
    private int pasosPorCuadro = 10;
    private long ultimoCuadro = 0;

    @Override
    public void start(Stage escenario) {
        resolvedor = new ResolvedorCircuito(circuito, controlador.getPuertos());

        BorderPane raiz = new BorderPane();
        raiz.getStyleClass().add("pantalla");

        raiz.setTop(construirBarra());
        raiz.setCenter(construirCentro());

        barraEstado = new Label("Listo. Elige un ejemplo o escribe un programa y pulsa «Ensamblar».");
        barraEstado.getStyleClass().add("barra-estado");
        barraEstado.setMaxWidth(Double.MAX_VALUE);
        raiz.setBottom(new VBox(consolaInferior(), barraEstado));

        Scene escena = new Scene(raiz, 1400, 860);
        String css = getClass().getResource("/tema/estilos.css").toExternalForm();
        escena.getStylesheets().add(css);

        escenario.setTitle("Simulador de Microcontrolador · ATmega328P · Práctica 3");
        escenario.setScene(escena);
        escenario.setOnCloseRequest(e -> detenerReloj());
        escenario.show();

        depuracion.actualizar(null);

        // El circuito reacciona a cualquier cambio de los puertos
        controlador.getPuertos().agregarObservador((ObservadorPuertos) () -> resolverCircuito());

        // Circuito inicial: el del ejemplo "Parpadeo"
        cargarEjemplo("parpadeo", false);
    }

    // ============================== BARRA SUPERIOR ===========================

    private ToolBar construirBarra() {
        Label etiquetaEjemplo = new Label("Ejemplo:");
        etiquetaEjemplo.getStyleClass().add("etiqueta");

        comboEjemplos = new ComboBox<>();
        comboEjemplos.getItems().addAll(EJEMPLOS.keySet());
        comboEjemplos.setValue("Parpadeo (LED PB0)");
        comboEjemplos.getStyleClass().add("combo-ejemplos");
        comboEjemplos.setOnAction(e -> alElegirEjemplo());

        Button ensamblar = new Button("Ensamblar");
        ensamblar.getStyleClass().add("boton-primario");
        ensamblar.setOnAction(e -> ensamblar());

        Button ejecutar = new Button("Ejecutar");
        ejecutar.getStyleClass().add("boton");
        ejecutar.setOnAction(e -> ejecutar());

        Button pausar = new Button("Pausar");
        pausar.getStyleClass().add("boton");
        pausar.setOnAction(e -> pausar());

        Button paso = new Button("Paso a paso");
        paso.getStyleClass().add("boton");
        paso.setOnAction(e -> pasoAPaso());

        Button reiniciar = new Button("Reiniciar");
        reiniciar.getStyleClass().add("boton-peligro");
        reiniciar.setOnAction(e -> reiniciar());

        Button limpiar = new Button("Limpiar consola");
        limpiar.getStyleClass().add("boton");
        limpiar.setOnAction(e -> {
            consola.clear();
            advertenciasMostradas.clear();
        });

        etiquetaPrograma = new Label("sin programa");
        etiquetaPrograma.getStyleClass().add("etiqueta-tenue");

        HBox relleno = new HBox();
        HBox.setHgrow(relleno, Priority.ALWAYS);

        ToolBar barra = new ToolBar(etiquetaEjemplo, comboEjemplos, ensamblar,
                ejecutar, pausar, paso, reiniciar, limpiar, relleno,
                etiquetaPrograma);
        barra.getStyleClass().add("barra");
        return barra;
    }

    // ================================= CENTRO ===============================

    private SplitPane construirCentro() {
        // --- Paleta de componentes ---
        Paleta paleta = new Paleta();
        paleta.setOnElegir(tipo -> {
            lienzo.activarColocacion(tipo);
            pistaCableado.setText("Modo colocación: «" + tipo.getNombre()
                    + "» — haz clic en el lienzo para colocarlo (Esc cancela).");
            estado("Colocando " + tipo.getNombre() + " en el lienzo.", false);
        });

        // --- Editor de ensamblador ---
        editor = new TextArea(PROGRAMA_INICIAL);
        editor.getStyleClass().add("editor");
        editor.setWrapText(false);
        editor.setPrefRowCount(20);

        errores = new ListView<>();
        errores.getStyleClass().add("errores");
        errores.setPrefHeight(110);

        Label tituloEditor = new Label("EDITOR · ENSAMBLADOR AVR");
        tituloEditor.getStyleClass().add("titulo");
        Label tituloErrores = new Label("ERRORES");
        tituloErrores.getStyleClass().add("seccion-titulo");

        VBox columnaIzquierda = new VBox(6, tituloEditor, editor,
                tituloErrores, errores);
        columnaIzquierda.setPadding(new Insets(8));
        columnaIzquierda.getStyleClass().add("panel");
        VBox.setVgrow(editor, Priority.ALWAYS);
        columnaIzquierda.setPrefWidth(400);
        columnaIzquierda.setMinWidth(280);

        // --- Lienzo del circuito (con scroll propio) ---
        lienzo = new Lienzo(circuito);
        lienzo.setOnCambio(() -> {
            resolverCircuito();
            actualizarPista();
        });

        ScrollPane scrollLienzo = new ScrollPane(lienzo);
        scrollLienzo.getStyleClass().add("scroll-lienzo");
        scrollLienzo.setFitToWidth(false);
        scrollLienzo.setFitToHeight(false);
        scrollLienzo.setPannable(true);
        scrollLienzo.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scrollLienzo.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);

        // Barra de zoom FUERA del scroll (evita el desborde)
        Button mas = new Button("+");
        mas.getStyleClass().add("boton");
        mas.setOnAction(e -> lienzo.ampliar());
        Button menos = new Button("−");
        menos.getStyleClass().add("boton");
        menos.setOnAction(e -> lienzo.reducir());
        Button cien = new Button("100 %");
        cien.getStyleClass().add("boton");
        cien.setOnAction(e -> lienzo.zoomAl100());

        pistaCableado = new Label();
        pistaCableado.getStyleClass().add("etiqueta-tenue");
        pistaCableado.setWrapText(false);

        HBox barraZoom = new HBox(6, new Label("Circuito:"), mas, menos, cien,
                pistaCableado);
        barraZoom.getStyleClass().add("barra-zoom");
        barraZoom.setPadding(new Insets(6, 8, 6, 8));

        VBox columnaCircuito = new VBox(barraZoom, scrollLienzo);
        VBox.setVgrow(scrollLienzo, Priority.ALWAYS);
        columnaCircuito.setMinWidth(360);

        // --- Depuración ---
        depuracion = new PanelDepuracion(controlador);

        SplitPane split = new SplitPane(paleta, columnaIzquierda,
                columnaCircuito, depuracion);
        split.setDividerPositions(0.12, 0.38, 0.76);
        return split;
    }

    /** Texto de ayuda según el modo actual del lienzo. */
    private void actualizarPista() {
        if (lienzo.getTipoColocacion() != null) {
            return; // ya lo puso el modo colocación
        }
        pistaCableado.setText("Clic en un terminal y luego en otro terminal para cablear · "
                + "doble clic opera botón/interruptor/POT · Supr elimina · Ctrl+rueda = zoom");
    }

    // =============================== INFERIOR ===============================

    private TextArea listado;

    private VBox consolaInferior() {
        consola = new TextArea();
        consola.setEditable(false);
        consola.getStyleClass().add("consola");
        consola.setWrapText(false);
        consola.setPrefRowCount(8);
        consola.setPromptText(
                "La consola muestra cada instrucción ejecutada y las advertencias "
                        + "de alimentación del circuito…");

        TabPane pestanas = new TabPane();
        Tab tabConsola = new Tab("Consola de ejecución", consola);
        TextArea areaListado = new TextArea();
        areaListado.getStyleClass().add("listado");
        areaListado.setEditable(false);
        areaListado.setWrapText(false);
        areaListado.setPrefRowCount(8);
        listado = areaListado;
        Tab tabListado = new Tab("Listado", areaListado);
        pestanas.getTabs().addAll(tabConsola, tabListado);
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        VBox caja = new VBox(pestanas);
        caja.setPadding(new Insets(8, 8, 0, 8));
        caja.getStyleClass().add("panel");
        VBox.setVgrow(pestanas, Priority.ALWAYS);
        caja.setPrefHeight(220);
        return caja;
    }

    // ============================ CIRCUITO/EJEMPLOS =========================

    /** Resuelve el circuito, repinta y avisa en consola lo que falte. */
    private void resolverCircuito() {
        if (resolviendo || resolvedor == null) {
            return;
        }
        resolviendo = true;
        try {
            resolvedor.resolver();
            for (String aviso : resolvedor.getAdvertencias()) {
                if (advertenciasMostradas.add(aviso)) {
                    consola.appendText(aviso + "\n");
                }
            }
            if (lienzo != null) {
                lienzo.pintar();
            }
        } finally {
            resolviendo = false;
        }
    }

    /**
     * Carga un ejemplo: escribe el .asm en el editor y coloca su circuito.
     *
     * @param archivo clave del archivo en /ejemplos
     * @param preguntar si el lienzo está modificado, pregunta antes de reemplazarlo
     */
    private void cargarEjemplo(String archivo, boolean preguntar) {
        // 1) Confirmación si el usuario modificó el circuito
        if (preguntar && lienzo.isModificado()) {
            Alert alerta = new Alert(Alert.AlertType.CONFIRMATION);
            alerta.setTitle("Reemplazar circuito");
            alerta.setHeaderText("El lienzo tiene cambios sin guardar.");
            alerta.setContentText("¿Reemplazar el circuito actual por el del ejemplo «"
                    + archivo + "»?");
            Optional<ButtonType> respuesta = alerta.showAndWait();
            if (respuesta.isEmpty() || respuesta.get() != ButtonType.OK) {
                // Cancelado: se queda el circuito actual y se restaura la
                // selección del combo al ejemplo que estaba cargado.
                restaurarComboEjemplo();
                estado("Carga de ejemplo cancelada: se conserva tu circuito.", false);
                return;
            }
        }

        // 2) Cargar el código .asm en el editor
        String texto = leerRecurso("/ejemplos/" + archivo + ".asm");
        if (texto != null) {
            editor.setText(texto);
            consola.appendText("=== Ejemplo cargado: " + archivo + ".asm ===\n");
        }

        // 3) Colocar el circuito correspondiente
        CircuitosEjemplo.construir(circuito, archivo);
        ejemploActual = archivo;
        advertenciasMostradas.clear();
        resolverCircuito();
        estado("Ejemplo «" + archivo + "» cargado: código + circuito. "
                + "Puedes modificarlo y cablear como quieras.", false);
    }

    /** Vuelve a marcar en el ComboBox el ejemplo que sigue cargado. */
    private void restaurarComboEjemplo() {
        String visible = null;
        for (Map.Entry<String, String> e : EJEMPLOS.entrySet()) {
            if (e.getValue().equals(ejemploActual)) {
                visible = e.getKey();
            }
        }
        if (visible != null) {
            comboEjemplos.setValue(visible);
        }
    }

    /** Acción del ComboBox de ejemplos (con confirmación si hay cambios). */
    private void alElegirEjemplo() {
        String archivo = EJEMPLOS.get(comboEjemplos.getValue());
        if (archivo == null || archivo.equals(ejemploActual)) {
            return;
        }
        cargarEjemplo(archivo, true);
    }

    private String leerRecurso(String ruta) {
        try (InputStream in = getClass().getResourceAsStream(ruta)) {
            if (in == null) {
                return null;
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }

    // ============================== ACCIONES ================================

    /** Ensambla el editor, muestra errores y carga el programa en la CPU. */
    private void ensamblar() {
        ResultadoEnsamblaje r = ensamblador.ensamblar(editor.getText());
        ultimoEnsamblaje = r;
        errores.getItems().clear();

        if (!r.esCorrecto()) {
            for (ErrorEnsamblaje e : r.errores) {
                errores.getItems().add(
                        String.format("Línea %d: %s", e.linea, e.mensaje));
            }
            hayProgramaCargado = false;
            estado("✗ Ensamblaje fallido: " + r.errores.size()
                    + " error(es). Revisa la lista de errores.", true);
            return;
        }

        hayProgramaCargado = true;
        controlador.cargarPrograma(r.palabras);
        listado.setText(r.listado());
        depuracion.setSimbolos(r.simbolosOrdenados());
        consola.appendText("=== Ensamblaje correcto: " + r.palabras.length
                + " palabras cargadas en la Flash ===\n" + r.listado() + "\n");
        etiquetaPrograma.setText(r.palabras.length + " palabras · inicio 0x"
                + String.format("%04X", r.inicio));
        depuracion.actualizar(null);
        resolverCircuito();
        estado("✓ Programa ensamblado y cargado. Pulsa «Ejecutar» o «Paso a paso».",
                false);
    }

    /** Arranca la ejecución continua (unos pasos por cuadro de animación). */
    private void ejecutar() {
        if (!asegurarPrograma()) {
            return;
        }
        if (controlador.isDetenido()) {
            estado("La CPU está detenida (" + controlador.getError()
                    + "). Pulsa «Reiniciar».", true);
            return;
        }
        ejecutando = true;
        ultimoCuadro = 0;
        reloj = new AnimationTimer() {
            @Override
            public void handle(long ahora) {
                if (!ejecutando) {
                    stop();
                    return;
                }
                if (ultimoCuadro == 0 || ahora - ultimoCuadro > 16_000_000L) {
                    ultimoCuadro = ahora;
                    correrPasos(pasosPorCuadro);
                }
            }
        };
        reloj.start();
        estado("▶ Ejecutando… (" + pasosPorCuadro + " pasos/cuadro)", false);
    }

    /** Detiene la ejecución continua. */
    private void pausar() {
        detenerReloj();
        estado("⏸ Pausado en PC=" + String.format("%04X", controlador.getPc()),
                false);
    }

    /** Ejecuta una sola instrucción. */
    private void pasoAPaso() {
        if (!asegurarPrograma()) {
            return;
        }
        detenerReloj();
        correrPasos(1);
    }

    /** Reinicia la CPU (registros, pila, banderas) sin borrar el programa. */
    private void reiniciar() {
        detenerReloj();
        controlador.reiniciar();
        consola.appendText("=== Reinicio de la CPU ===\n");
        depuracion.actualizar(null);
        resolverCircuito();
        estado("↺ CPU reiniciada (PC=0, SP=tope de SRAM).", false);
    }

    // =============================== AUXILIARES =============================

    /** Ejecuta {@code n} pasos y refresca la interfaz con sus resultados. */
    private void correrPasos(int n) {
        if (controlador.isDetenido()) {
            detenerReloj();
            estado("■ CPU detenida: " + controlador.getError(), true);
            return;
        }
        List<PasoEjecucion> hechos = controlador.ejecutar(n);
        PasoEjecucion ultimo = hechos.isEmpty() ? null
                : hechos.get(hechos.size() - 1);

        for (PasoEjecucion p : hechos) {
            consola.appendText(p.aTexto() + "\n");
        }
        // La consola no debe crecer sin límite
        if (consola.getLength() > 60_000) {
            consola.replaceText(0, 20_000, "");
        }

        depuracion.actualizar(ultimo);
        resolverCircuito();

        if (controlador.isDetenido()) {
            detenerReloj();
            estado("■ CPU detenida: " + controlador.getError(), true);
        }
    }

    /** Garantiza que haya un programa válido antes de ejecutar. */
    private boolean asegurarPrograma() {
        if (hayProgramaCargado) {
            return true;
        }
        ensamblar();
        return hayProgramaCargado;
    }

    private void detenerReloj() {
        ejecutando = false;
        if (reloj != null) {
            reloj.stop();
            reloj = null;
        }
    }

    private void estado(String texto, boolean error) {
        if (barraEstado == null) {
            return;
        }
        barraEstado.setText(texto);
        barraEstado.getStyleClass().setAll("barra-estado");
        if (error) {
            barraEstado.getStyleClass().add("error");
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
