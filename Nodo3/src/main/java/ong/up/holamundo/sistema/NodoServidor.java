package ong.up.holamundo.sistema;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.ServerSocket;
import java.net.Socket;

/**
 * NodoServidor — Nodo de la Red Hospitalaria Distribuida
 *
 * Actúa como router dentro de la red interna del hospital.
 * Gestiona la recepción de solicitudes clínicas (estudios) enviadas
 * por médicos, las distribuye por broadcast a todos los departamentos
 * conectados y enruta los resultados de regreso al médico solicitante.
 *
 * Protocolo de mensajes:
 *   destinatario=1 → Solicitud de estudio  (broadcast a la red)
 *   destinatario=2 → Resultado del estudio (retorno al médico)
 */
public class NodoServidor {
    private final int         puerto;
    private final NodoManager manager = new NodoManager("config.txt");

    public NodoServidor(int puerto) {
        this.puerto = puerto;
    }

    public void iniciar() {
        new Thread(() -> {
            try (ServerSocket serverSocket = new ServerSocket(puerto)) {
                System.out.println("🏥 Nodo hospitalario activo en puerto " + puerto);
                while (true) {
                    Socket cliente = serverSocket.accept();

                    BufferedReader reader = new BufferedReader(
                        new InputStreamReader(cliente.getInputStream()));
                    String tipo = reader.readLine();

                    if ("NODO".equals(tipo)) {
                        manager.agregarVecino(cliente);
                        System.out.println("🔗 Nodo hospitalario vecino conectado: "
                            + cliente.getRemoteSocketAddress());
                    } else {
                        manager.agregarCelula(cliente);
                        System.out.println("🏨 Estación clínica/departamento conectado: "
                            + cliente.getRemoteSocketAddress());
                    }

                    new Thread(() -> manejarCliente(cliente)).start();
                }
            } catch (IOException e) {
                System.err.println("Error en NodoServidor: " + e.getMessage());
            }
        }).start();
    }

    private void manejarCliente(Socket socket) {
        boolean esCelula = manager.getCelulasConectadas().contains(socket);

        try {
            while (true) {
                ProtocoloMensaje mensaje     = ProtocoloMensaje.recibir(socket.getInputStream());
                short            destinatario = mensaje.getDestinatario();
                String           folio        = mensaje.getHashEvento();

                if (destinatario == 1) {
                    // Solicitud de estudio clínico: registrar folio y hacer broadcast
                    if (!manager.registrarEvento(folio)) {
                        System.out.println("⚠️  Solicitud duplicada ignorada | Folio: " + folio);
                        continue;
                    }
                    System.out.println("📨 Nueva solicitud clínica recibida | Folio: " + folio
                        + " | " + mensaje.getMensaje());

                    // Broadcast a nodos vecinos
                    for (Socket vecino : manager.getVecinos()) {
                        if (!vecino.equals(socket)) enviarMensaje(mensaje, vecino);
                    }
                    // Broadcast a departamentos conectados
                    for (Socket celula : manager.getCelulasConectadas()) {
                        if (!celula.equals(socket)) enviarMensaje(mensaje, celula);
                    }

                } else if (destinatario == 2) {
                    System.out.println("📋 Resultado de estudio recibido | Folio: " + folio);

                    if (esCelula) {
                        // Resultado originado por un departamento:
                        // 1) reenviar a nodos vecinos (para que llegue a otros nodos)
                        for (Socket vecino : manager.getVecinos()) {
                            enviarMensaje(mensaje, vecino);
                        }
                        // 2) entregar directamente a otras células del mismo nodo (solicitante local)
                        for (Socket celula : manager.getCelulasConectadas()) {
                            if (!celula.equals(socket)) enviarMensaje(mensaje, celula);
                        }
                    } else {
                        // Resultado recibido desde otro nodo: entregar a estaciones médicas locales
                        for (Socket celula : manager.getCelulasConectadas()) {
                            enviarMensaje(mensaje, celula);
                        }
                    }
                }
            }
        } catch (IOException e) {
            System.err.println("Conexión cerrada con: " + socket.getRemoteSocketAddress()
                + " — " + e.getMessage());
        }
    }

    private void enviarMensaje(ProtocoloMensaje mensaje, Socket destino) {
        try {
            mensaje.enviar(destino.getOutputStream());
        } catch (IOException ex) {
            System.err.println("Error enviando mensaje a "
                + destino.getRemoteSocketAddress() + ": " + ex.getMessage());
        }
    }
}
