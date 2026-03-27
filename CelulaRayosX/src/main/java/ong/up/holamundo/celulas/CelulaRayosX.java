package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Departamento de Rayos X — Servicio 2
 *
 * Procesa solicitudes de estudios radiológicos (tórax, extremidades,
 * columna, etc.) recibidas desde los médicos a través de la red
 * hospitalaria distribuida.
 *
 * Conecta al nodo hospitalario en puerto 31013.
 */
public class CelulaRayosX {

    private static final String DEPARTAMENTO = "Rayos X";
    private static final String HUELLA = java.util.UUID.randomUUID().toString();

    // Hallazgos simulados según ID del paciente
    private static final String[] HALLAZGOS = {
        "Sin alteraciones óseas. Campos pulmonares limpios.",
        "Consolidación basal izquierda. Posible neumonía incipiente.",
        "Sin fracturas detectadas. Densidad ósea adecuada.",
        "Derrame pleural leve bilateral. Silueta cardíaca normal.",
        "Fractura no desplazada en radio distal derecho.",
        "Sin hallazgos patológicos. Estructuras normales."
    };

    public static void main(String[] args) {
        String host   = "localhost";
        int    puerto = 31013;

        try (Socket socket = new Socket(host, puerto)) {
            System.out.println("🩻 " + DEPARTAMENTO + " conectado al nodo " + host + ":" + puerto);
            System.out.println("🧬 Huella del departamento: " + HUELLA);

            InputStream  in  = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            out.write("CELULA\n".getBytes());
            out.flush();

            while (true) {
                ProtocoloMensaje msg = ProtocoloMensaje.recibir(in);

                // Atender solo solicitudes de tipo Rayos X (servicio = 2)
                if (msg.getDestinatario() == 1 && msg.getNumeroServicio() == 2) {
                    try {
                        JSONObject entrada = new JSONObject(msg.getMensaje());
                        int    pacienteId  = entrada.getInt("pacienteId");
                        int    prioridad   = entrada.getInt("prioridad");

                        String hallazgo   = HALLAZGOS[pacienteId % HALLAZGOS.length];
                        String nivelPrio  = (prioridad == 1) ? "URGENTE" : "NORMAL";

                        String resultado =
                            "RX: " + hallazgo +
                            " | Prioridad: " + nivelPrio +
                            " | Radiología firmada.";

                        JSONObject salida = new JSONObject()
                            .put("resultado",    resultado)
                            .put("departamento", DEPARTAMENTO)
                            .put("folio",        msg.getHashEvento())
                            .put("huella",       HUELLA);

                        ProtocoloMensaje respuesta = new ProtocoloMensaje(
                            (short) 2,
                            (short) 5,
                            msg.getHuella(),
                            msg.getHashEvento(),
                            salida.toString()
                        );
                        respuesta.enviar(out);

                        System.out.println("🩻 RX procesado | Paciente: " + pacienteId
                            + " | " + hallazgo);

                    } catch (Exception ex) {
                        System.err.println("Error procesando solicitud de Rayos X: " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error en " + DEPARTAMENTO + ": " + e.getMessage());
        }
    }
}
