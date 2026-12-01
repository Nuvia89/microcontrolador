package simulador.ui;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import simulador.almacenamiento.AlmacenamientoDatos;
import simulador.controlador.Controlador;
import simulador.controlador.PasoEjecucion;
import simulador.procesamiento.ProcesamientoSenales;

/**
 * Panel de depuración: registros, banderas (SREG), memoria (volcado hex) y
 * símbolos del ensamblaje. Se actualiza después de cada paso de ejecución.
 */
public class PanelDepuracion extends VBox {

    private final Controlador controlador;
    private final Label[] etiquetasRegistro = new Label[AlmacenamientoDatos.NUM_REGISTROS];
    private final Label[] etiquetasBandera = new Label[8];
    private final Label pc;
    private final Label sp;
    private final Label ciclos;
    private final Label sreg;
    private final TextArea memoria;
    private final TextArea simbolos;

    private static final String[] NOMBRES_BANDERAS = {"C", "Z", "N", "V", "H", "S", "T", "I"};

    public PanelDepuracion(Controlador controlador) {
        this.controlador = controlador;
        setSpacing(8);
        setPadding(new Insets(8));
        getStyleClass().add("panel-borde");
        setPrefWidth(300);

        Label titulo = new Label("DEPURACIÓN");
        titulo.getStyleClass().add("titulo");

        // ------------------------------ Registros ------------------------------
        Label secReg = new Label("REGISTROS (r0–r31)");
        secReg.getStyleClass().add("seccion-titulo");

        GridPane rejilla = new GridPane();
        rejilla.setHgap(4);
        rejilla.setVgap(4);
        for (int i = 0; i < AlmacenamientoDatos.NUM_REGISTROS; i++) {
            Label l = new Label(String.format("r%-2d 00", i));
            l.getStyleClass().add("registro");
            l.setPrefWidth(64);
            etiquetasRegistro[i] = l;
            rejilla.add(l, i % 4, i / 4);
        }

        // ------------------------------ Banderas ------------------------------
        Label secBand = new Label("BANDERAS (SREG)");
        secBand.getStyleClass().add("seccion-titulo");
        HBox banda = new HBox(4);
        banda.getStyleClass().add("banderas");
        for (int i = 0; i < 8; i++) {
            Label l = new Label(NOMBRES_BANDERAS[i] + "=0");
            l.getStyleClass().add("bandera");
            etiquetasBandera[i] = l;
            banda.getChildren().add(l);
        }

        // --------------------------- Estado de la CPU -------------------------
        Label secCpu = new Label("ESTADO DE LA CPU");
        secCpu.getStyleClass().add("seccion-titulo");
        pc = campo("PC");
        sp = campo("SP");
        ciclos = campo("CICLOS");
        sreg = campo("SREG");
        GridPane cpu = new GridPane();
        cpu.setHgap(10);
        cpu.setVgap(4);
        cpu.add(pc, 0, 0);
        cpu.add(sp, 1, 0);
        cpu.add(ciclos, 0, 1);
        cpu.add(sreg, 1, 1);

        // -------------------------------- Memoria ----------------------------
        TabPane pestanas = new TabPane();

        memoria = new TextArea();
        memoria.setEditable(false);
        memoria.getStyleClass().add("consola");
        memoria.setPrefRowCount(10);
        memoria.setWrapText(false);

        simbolos = new TextArea();
        simbolos.setEditable(false);
        simbolos.getStyleClass().add("consola");
        simbolos.setPrefRowCount(10);
        simbolos.setWrapText(false);

        pestanas.getTabs().add(new Tab("Memoria", memoria));
        pestanas.getTabs().add(new Tab("Símbolos", simbolos));
        pestanas.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        setSimbolos("");

        getChildren().addAll(titulo, secReg, rejilla, secBand, banda,
                secCpu, cpu, pestanas);
    }

    private static Label campo(String nombre) {
        Label l = new Label(nombre + ": --");
        l.getStyleClass().addAll("valor", "etiqueta");
        return l;
    }

    /**
     * Refresca todos los valores con el estado actual del controlador.
     * @param ultimo paso ejecutado (para resaltar los registros modificados);
     *                puede ser {@code null} al inicio.
     */
    public void actualizar(PasoEjecucion ultimo) {
        AlmacenamientoDatos m = controlador.getAlmacenamiento();
        ProcesamientoSenales alu = controlador.getAlu();

        for (int i = 0; i < AlmacenamientoDatos.NUM_REGISTROS; i++) {
            Label l = etiquetasRegistro[i];
            l.setText(String.format("r%-2d %02X", i, m.leerRegistro(i)));
            boolean modificado = ultimo != null
                    && ultimo.registrosModificados.contains(i);
            l.getStyleClass().setAll("registro");
            if (modificado) {
                l.getStyleClass().add("modificado");
            }
        }

        boolean[] activas = {
            alu.isC(), alu.isZ(), alu.isN(), alu.isV(),
            alu.isH(), alu.isS(), alu.getFlag(ProcesamientoSenales.BIT_T),
            alu.isI()
        };
        for (int i = 0; i < 8; i++) {
            etiquetasBandera[i].setText(NOMBRES_BANDERAS[i] + "="
                    + (activas[i] ? 1 : 0));
            etiquetasBandera[i].getStyleClass().setAll("bandera");
            if (activas[i]) {
                etiquetasBandera[i].getStyleClass().add("activa");
            }
        }

        pc.setText(String.format("PC: %04X", controlador.getPc()));
        sp.setText(String.format("SP: %04X", controlador.getSp()));
        ciclos.setText("CICLOS: " + controlador.getCiclos());
        sreg.setText("SREG: " + simulador.util.Hex.a(alu.getSreg(), 2));

        // Volcado de la región de datos alrededor de la SRAM y la E/S
        memoria.setText(m.volcadoHex(0x100, 0x100, 16));
    }

    /** Carga la lista de símbolos del último ensamblaje (o vacío). */
    public void setSimbolos(String texto) {
        simbolos.setText(texto == null || texto.isEmpty()
                ? "(sin símbolos: ensambla un programa)" : texto);
    }
}
