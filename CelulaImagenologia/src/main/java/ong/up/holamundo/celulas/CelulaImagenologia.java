package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Departamento de Imagenología — Servicio 3
 *
 * Procesa solicitudes de estudios de imagen (ultrasonido, TAC, resonancia,
 * ecografías) recibidas desde los médicos a través de la red hospitalaria
 * distribuida.
 *
 * Conecta al nodo hospitalario en puerto 31011.
 */
public class CelulaImagenologia {

    private static final String DEPARTAMENTO = "Imagenología";
    private static final String HUELLA = java.util.UUID.randomUUID().toString();

    private static final String[] HALLAZGOS = {
        "Ecografía abdominal: Sin hallazgos patológicos. Hígado y bazo normales.",
        "TAC abdomen: Imagen quística simple hepática de 2.3 cm. Sin otras alteraciones.",
        "USG pélvico: Engrosamiento endometrial leve. Sugerido seguimiento.",
        "Doppler renal: Flujo vascular normal bilateral. Sin hidronefrosis.",
        "Resonancia magnética cerebral: Sin lesiones focales. Estructuras normales.",
        "Ecografía tiroidea: Nódulo tiroideo izquierdo 0.8 cm. TIRADS 2."
    };

    public static void main(String[] args) {
        String host   = "localhost";
        int    puerto = 31011;

        try (Socket socket = new Socket(host, puerto)) {
            System.out.println("🖥️ " + DEPARTAMENTO + " conectado al nodo " + host + ":" + puerto);
            System.out.println("🧬 Huella del departamento: " + HUELLA);

            InputStream  in  = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            out.write("CELULA\n".getBytes());
            out.flush();

            while (true) {
                ProtocoloMensaje msg = ProtocoloMensaje.recibir(in);

                // Atender solo solicitudes de tipo Imagenología (servicio = 3)
                if (msg.getDestinatario() == 1 && msg.getNumeroServicio() == 3) {
                    try {
                        JSONObject entrada = new JSONObject(msg.getMensaje());
                        int    pacienteId  = entrada.getInt("pacienteId");
                        int    prioridad   = entrada.getInt("prioridad");

                        String hallazgo   = HALLAZGOS[pacienteId % HALLAZGOS.length];
                        String nivelPrio  = (prioridad == 1) ? "URGENTE" : "NORMAL";

                        String resultado =
                            hallazgo +
                            " | Prioridad: " + nivelPrio +
                            " | Informe firmado por radiólogo.";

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

                        System.out.println("🖥️ IMAGEN procesada | Paciente: " + pacienteId
                            + " | " + hallazgo);

                    } catch (Exception ex) {
                        System.err.println("Error procesando solicitud de Imagenología: " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error en " + DEPARTAMENTO + ": " + e.getMessage());
        }
    }
}
