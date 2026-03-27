package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.OutputStream;
import java.util.Map;
import java.util.Queue;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;

public class GestorMensajesSalida {
    private final OutputStream out;
    private final String huella;
    private final Consumer<String> registrarHash;
    private final Map<Short, Queue<ProtocoloMensaje>> colasPorServicio = new ConcurrentHashMap<>();
    private final Map<Short, Boolean> esperandoAck = new ConcurrentHashMap<>();

    public GestorMensajesSalida(OutputStream out, String huella, Consumer<String> registrarHash) {
        this.out = out;
        this.huella = huella;
        this.registrarHash = registrarHash;
        for (short servicio = 1; servicio <= 4; servicio++) {
            colasPorServicio.put(servicio, new ConcurrentLinkedQueue<>());
            esperandoAck.put(servicio, false);
        }
        iniciarHiloDeEnvio();
    }

    /**
     * Encola una solicitud clínica para envío a la red hospitalaria.
     *
     * @param servicio     Código del departamento: 1=Laboratorio, 2=Rayos X, 3=Imagenología, 4=Cultivos
     * @param pacienteId   Identificador numérico del paciente
     * @param prioridad    Nivel de urgencia: 1=Urgente, 2=Normal
     * @param tipoEstudio  Nombre del tipo de estudio solicitado
     */
    public void enviar(short servicio, int pacienteId, int prioridad, String tipoEstudio) {
        try {
            JSONObject json = new JSONObject();
            json.put("tipoEstudio", tipoEstudio);
            json.put("pacienteId", pacienteId);
            json.put("prioridad", prioridad);

            String folio = UUID.randomUUID().toString();
            registrarHash.accept(folio);

            ProtocoloMensaje mensaje = new ProtocoloMensaje(
                (short) 1,
                servicio,
                huella,
                folio,
                json.toString()
            );

            colasPorServicio.get(servicio).add(mensaje);
            System.out.println("📥 Solicitud clínica encolada | Departamento: " + servicio
                + " | Paciente: " + pacienteId + " | Folio: " + folio);

        } catch (Exception e) {
            System.err.println("Error al construir solicitud clínica: " + e.getMessage());
        }
    }

    public void registrarAck(String folio, short servicio) {
        esperandoAck.put(servicio, false);
        System.out.println("✔️ ACK recibido para departamento " + servicio + " | Folio: " + folio);
    }

    private void iniciarHiloDeEnvio() {
        new Thread(() -> {
            while (true) {
                try {
                    for (short servicio : colasPorServicio.keySet()) {
                        if (!esperandoAck.get(servicio)) {
                            Queue<ProtocoloMensaje> cola = colasPorServicio.get(servicio);
                            ProtocoloMensaje siguiente = cola.poll();
                            if (siguiente != null) {
                                siguiente.enviar(out);
                                esperandoAck.put(servicio, true);
                                System.out.println("📤 Solicitud enviada a la red | Departamento: "
                                    + servicio + " | Folio: " + siguiente.getHashEvento());
                            }
                        }
                    }
                    Thread.sleep(50);
                } catch (Exception e) {
                    System.err.println("Error en hilo de envío clínico: " + e.getMessage());
                }
            }
        }, "Hilo-Envio-Solicitudes-Clinicas").start();
    }
}
