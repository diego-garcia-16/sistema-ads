package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Departamento de Laboratorio Clínico — Servicio 1
 *
 * Procesa solicitudes de análisis de laboratorio (biometría hemática,
 * química sanguínea, etc.) recibidas desde los médicos a través de
 * la red hospitalaria distribuida.
 *
 * Conecta al nodo hospitalario en puerto 31014.
 */
public class CelulaLaboratorio {

    private static final String DEPARTAMENTO = "Laboratorio Clínico";
    private static final String HUELLA = java.util.UUID.randomUUID().toString();

    public static void main(String[] args) {
        String host   = "localhost";
        int    puerto = 31014;

        try (Socket socket = new Socket(host, puerto)) {
            System.out.println("🔬 " + DEPARTAMENTO + " conectado al nodo " + host + ":" + puerto);
            System.out.println("🧬 Huella del departamento: " + HUELLA);

            InputStream  in  = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            out.write("CELULA\n".getBytes());
            out.flush();

            while (true) {
                ProtocoloMensaje msg = ProtocoloMensaje.recibir(in);

                // Atender solo solicitudes de tipo Laboratorio (servicio = 1)
                if (msg.getDestinatario() == 1 && msg.getNumeroServicio() == 1) {
                    try {
                        JSONObject entrada = new JSONObject(msg.getMensaje());
                        int    pacienteId  = entrada.getInt("pacienteId");
                        int    prioridad   = entrada.getInt("prioridad");
                        String tipoEstudio = entrada.getString("tipoEstudio");

                        // Simular resultados de laboratorio basados en ID del paciente
                        int glucosa       = 80  + (pacienteId % 40);
                        int hemoglobina   = 11  + (pacienteId % 6);
                        int leucocitos    = 4   + (pacienteId % 8);
                        int plaquetas     = 150 + (pacienteId % 100);
                        String nivelPrio  = (prioridad == 1) ? "URGENTE" : "NORMAL";

                        String resultado =
                            "Glucosa: "        + glucosa     + " mg/dL | " +
                            "Hemoglobina: "    + hemoglobina + ".2 g/dL | " +
                            "Leucocitos: "     + leucocitos  + ".8 mil/µL | " +
                            "Plaquetas: "      + plaquetas   + " mil/µL | " +
                            "Prioridad: "      + nivelPrio;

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

                        System.out.println("🔬 LAB procesado | Paciente: " + pacienteId
                            + " | " + resultado);

                    } catch (Exception ex) {
                        System.err.println("Error procesando solicitud de laboratorio: " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error en " + DEPARTAMENTO + ": " + e.getMessage());
        }
    }
}
