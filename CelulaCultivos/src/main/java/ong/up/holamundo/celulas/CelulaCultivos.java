package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

/**
 * Departamento de Cultivos Microbiológicos — Servicio 4
 *
 * Procesa solicitudes de cultivos bacteriológicos, antibiogramas y
 * estudios microbiológicos recibidas desde los médicos a través de
 * la red hospitalaria distribuida.
 *
 * Conecta al nodo hospitalario en puerto 31012.
 */
public class CelulaCultivos {

    private static final String DEPARTAMENTO = "Cultivos Microbiológicos";
    private static final String HUELLA = java.util.UUID.randomUUID().toString();

    private static final String[] RESULTADOS_CULTIVO = {
        "Hemocultivo: Negativo a 48h. Sin crecimiento bacteriano.",
        "Urocultivo: Crecimiento de E. coli >100,000 UFC/mL. Sensible a ciprofloxacino.",
        "Cultivo de secreción: Staphylococcus aureus MSSA. Antibiograma adjunto.",
        "Coprocultivo: Salmonella spp. detectada. Notificación epidemiológica iniciada.",
        "Cultivo LCR: Sin crecimiento a 72h. Negativo para bacterias.",
        "Cultivo de herida: Pseudomonas aeruginosa. Resistente a ampicilina."
    };

    public static void main(String[] args) {
        String host   = "localhost";
        int    puerto = 31012;

        try (Socket socket = new Socket(host, puerto)) {
            System.out.println("🧫 " + DEPARTAMENTO + " conectado al nodo " + host + ":" + puerto);
            System.out.println("🧬 Huella del departamento: " + HUELLA);

            InputStream  in  = socket.getInputStream();
            OutputStream out = socket.getOutputStream();

            out.write("CELULA\n".getBytes());
            out.flush();

            while (true) {
                ProtocoloMensaje msg = ProtocoloMensaje.recibir(in);

                // Atender solo solicitudes de tipo Cultivos (servicio = 4)
                if (msg.getDestinatario() == 1 && msg.getNumeroServicio() == 4) {
                    try {
                        JSONObject entrada = new JSONObject(msg.getMensaje());
                        int    pacienteId  = entrada.getInt("pacienteId");
                        int    prioridad   = entrada.getInt("prioridad");

                        String resultadoCultivo = RESULTADOS_CULTIVO[pacienteId % RESULTADOS_CULTIVO.length];
                        String nivelPrio        = (prioridad == 1) ? "URGENTE" : "NORMAL";

                        String resultado =
                            resultadoCultivo +
                            " | Prioridad: " + nivelPrio +
                            " | Firmado por microbiólogo.";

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

                        System.out.println("🧫 CULTIVO procesado | Paciente: " + pacienteId
                            + " | " + resultadoCultivo);

                    } catch (Exception ex) {
                        System.err.println("Error procesando solicitud de Cultivos: " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error en " + DEPARTAMENTO + ": " + e.getMessage());
        }
    }
}
