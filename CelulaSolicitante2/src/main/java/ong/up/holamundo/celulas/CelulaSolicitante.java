package ong.up.holamundo.celulas;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Módulo de Urgencias — Estación Solicitante 2
 *
 * Representa el módulo de urgencias del hospital, que origina
 * solicitudes de estudios con alta prioridad hacia los departamentos
 * a través de la red distribuida de nodos hospitalarios.
 *
 * Departamentos disponibles:
 *   1 = Laboratorio Clínico
 *   2 = Rayos X
 *   3 = Imagenología
 *   4 = Cultivos Microbiológicos
 */
public class CelulaSolicitante extends Application {

    private TextField      pacienteIdField;
    private ComboBox<String> prioridadBox;
    private ComboBox<String> tipoEstudioBox;
    private Label          resultadoLabel;

    private Socket         socket;
    private OutputStream   out;
    private InputStream    in;

    private final Set<String> foliosPendientes = ConcurrentHashMap.newKeySet();
    private static final String HUELLA_MEDICO = UUID.randomUUID().toString();
    private GestorMensajesSalida gestor;

    @Override
    public void start(Stage stage) {
        // ── Controles ────────────────────────────────────
        pacienteIdField = new TextField();
        pacienteIdField.setPromptText("Ej: 2055");

        prioridadBox = new ComboBox<>();
        prioridadBox.getItems().addAll("1 - Urgente", "2 - Normal");
        prioridadBox.setValue("1 - Urgente");

        tipoEstudioBox = new ComboBox<>();
        tipoEstudioBox.getItems().addAll("laboratorio", "rayosx", "imagenologia", "cultivos");
        tipoEstudioBox.setValue("rayosx");

        Button enviarBtn = new Button("Enviar Solicitud URGENTE");
        enviarBtn.setStyle("-fx-font-weight: bold; -fx-font-size: 13px; -fx-background-color: #C0392B; -fx-text-fill: white;");

        resultadoLabel = new Label("Resultado del estudio: (pendiente)");
        resultadoLabel.setWrapText(true);

        enviarBtn.setOnAction(e -> enviarSolicitud());

        // ── Layout ───────────────────────────────────────
        VBox layout = new VBox(10,
            new Label("═══ Módulo de Urgencias ═══"),
            new Label("ID del Paciente:"),
            pacienteIdField,
            new Label("Prioridad:"),
            prioridadBox,
            new Label("Tipo de Estudio:"),
            tipoEstudioBox,
            enviarBtn,
            new Separator(),
            resultadoLabel
        );
        layout.setPadding(new Insets(20));

        stage.setScene(new Scene(layout, 340, 380));
        stage.setTitle("Módulo de Urgencias — Estación 2");
        stage.show();

        System.out.println("🚨 Módulo de Urgencias iniciado");
        System.out.println("🔐 ID de esta estación (huella): " + HUELLA_MEDICO);

        new Thread(this::iniciarConexion).start();
    }

    private void iniciarConexion() {
        try {
            socket = new Socket("localhost", 31014);
            out = socket.getOutputStream();
            in  = socket.getInputStream();
            out.write("CELULA\n".getBytes());
            out.flush();

            gestor = new GestorMensajesSalida(out, HUELLA_MEDICO, foliosPendientes::add);

            System.out.println("🔗 Conectado al nodo hospitalario en puerto 31014");

            while (true) {
                ProtocoloMensaje respuesta = ProtocoloMensaje.recibir(in);
                short servicio = respuesta.getNumeroServicio();
                String folio   = respuesta.getHashEvento();

                if (respuesta.getDestinatario() == 2) {
                    if (servicio == 99) {
                        gestor.registrarAck(folio, (short) 1);

                    } else if (servicio == 5 && foliosPendientes.contains(folio)) {
                        foliosPendientes.remove(folio);
                        JSONObject json = new JSONObject(respuesta.getMensaje());

                        String resultado    = json.optString("resultado", "Sin resultado");
                        String departamento = json.optString("departamento", "Desconocido");
                        String huellaDepto  = json.optString("huella", "desconocida");

                        System.out.println("✅ Resultado recibido | Folio: " + folio);
                        System.out.println("🏨 Respondió: " + departamento);
                        System.out.println("📋 " + resultado);

                        Platform.runLater(() -> {
                            resultadoLabel.setText("Resultado: " + resultado);

                            Alert alert = new Alert(Alert.AlertType.INFORMATION);
                            alert.setTitle("Resultado del Estudio Clínico — URGENCIAS");
                            alert.setHeaderText("Departamento: " + departamento);
                            alert.setContentText(
                                "Resultado:\n" + resultado +
                                "\n\nFolio: " + folio +
                                "\nDepartamento ID: " + huellaDepto
                            );
                            alert.showAndWait();
                        });
                    }
                }
            }
        } catch (Exception ex) {
            ex.printStackTrace();
        }
    }

    private void enviarSolicitud() {
        try {
            String estudio    = tipoEstudioBox.getValue();
            int    pacienteId = Integer.parseInt(pacienteIdField.getText().trim());
            int    prioridad  = prioridadBox.getValue().startsWith("1") ? 1 : 2;

            short servicio;
            switch (estudio) {
                case "laboratorio"  -> servicio = 1;
                case "rayosx"       -> servicio = 2;
                case "imagenologia" -> servicio = 3;
                case "cultivos"     -> servicio = 4;
                default -> throw new IllegalArgumentException("Tipo de estudio no reconocido");
            }

            gestor.enviar(servicio, pacienteId, prioridad, estudio);
            Platform.runLater(() -> resultadoLabel.setText("Resultado del estudio: (esperando respuesta...)"));

        } catch (NumberFormatException ex) {
            Platform.runLater(() -> resultadoLabel.setText("Error: ID de paciente debe ser un número entero."));
        } catch (Exception ex) {
            Platform.runLater(() -> resultadoLabel.setText("Error: " + ex.getMessage()));
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
