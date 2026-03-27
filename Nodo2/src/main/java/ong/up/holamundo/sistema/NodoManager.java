package ong.up.holamundo.sistema;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.*;
import java.net.Socket;
import java.util.*;
import java.util.concurrent.*;

/**
 * NodoManager — Gestor de Conexiones del Nodo Hospitalario
 *
 * Administra:
 *  - Nodos vecinos (otros nodos de la red hospitalaria)
 *  - Estaciones clínicas y departamentos conectados a este nodo
 *  - Registro de folios procesados para evitar solicitudes duplicadas
 *  - Reconexión automática a nodos vecinos caídos (cada 3 segundos)
 */
public class NodoManager {
    private static final Logger logger = LogManager.getLogger(NodoManager.class);

    private final List<Socket> vecinos            = Collections.synchronizedList(new ArrayList<>());
    private final List<Socket> celulasConectadas  = Collections.synchronizedList(new ArrayList<>());
    private final Set<String>  foliosProcesados   = Collections.synchronizedSet(new HashSet<>());
    private final List<String> pendientesReconectar = new ArrayList<>();

    public NodoManager(String archivoConfig) {
        cargarVecinos(archivoConfig);
        iniciarReconexiones();
    }

    private void cargarVecinos(String archivoConfig) {
        try (BufferedReader reader = new BufferedReader(new FileReader(archivoConfig))) {
            String linea;
            while ((linea = reader.readLine()) != null) {
                pendientesReconectar.add(linea.trim());
            }
        } catch (IOException e) {
            logger.error("Error cargando topología de nodos vecinos: {}", e.getMessage());
        }
    }

    private void iniciarReconexiones() {
        Executors.newSingleThreadScheduledExecutor().scheduleAtFixedRate(() -> {
            Iterator<String> it = pendientesReconectar.iterator();
            while (it.hasNext()) {
                String   linea  = it.next();
                String[] partes = linea.split(":");
                String   host   = partes[0];
                int      puerto = Integer.parseInt(partes[1]);
                try {
                    Socket       socket = new Socket(host, puerto);
                    OutputStream out    = socket.getOutputStream();
                    out.write("NODO\n".getBytes());
                    out.flush();
                    vecinos.add(socket);
                    logger.info("🔗 Reconexión exitosa a nodo hospitalario {}:{}", host, puerto);
                    it.remove();
                } catch (IOException ignored) {
                    logger.debug("⏳ Esperando nodo vecino {}:{}...", host, puerto);
                }
            }
        }, 0, 3, TimeUnit.SECONDS);
    }

    public List<Socket> getVecinos() {
        return vecinos;
    }

    public List<Socket> getCelulasConectadas() {
        return celulasConectadas;
    }

    public void agregarCelula(Socket socket) {
        celulasConectadas.add(socket);
        System.out.println("🏨 Estación clínica registrada: " + socket.getRemoteSocketAddress());
    }

    public void agregarVecino(Socket socket) {
        vecinos.add(socket);
        System.out.println("🔗 Nodo hospitalario vecino registrado: " + socket.getRemoteSocketAddress());
    }

    /**
     * Registra un folio de solicitud clínica.
     * @return true si es nuevo (procesar), false si es duplicado (descartar)
     */
    public boolean registrarEvento(String folio) {
        return foliosProcesados.add(folio);
    }
}
