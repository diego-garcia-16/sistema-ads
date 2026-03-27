package ong.up.holamundo.celulas;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;

public class CelulaDivison {
    private static final String HUELLA = java.util.UUID.randomUUID().toString();
    public static void main(String[] args) {
        String host = "localhost";
        int puerto = 31012;
        
        try (Socket socket = new Socket(host, puerto)) {
            System.out.println("Célula-Servidor conectada al nodo " + host + ":" + puerto);
            System.out.println("🧬 Huella de identidad: " + HUELLA);
            InputStream in = socket.getInputStream();
            OutputStream out = socket.getOutputStream();
            
            out.write("CELULA\n".getBytes());
            out.flush();

            while (true) {
                ProtocoloMensaje msg = ProtocoloMensaje.recibir(in);

                if (msg.getDestinatario() == 1 && msg.getNumeroServicio() == 4) {
                    try {
                        JSONObject entrada = new JSONObject(msg.getMensaje());
                        int n1 = entrada.getInt("n1");
                        int n2 = entrada.getInt("n2");
                        

                        int resultado = (n2 != 0 ? n1 / n2 : 0);

                        JSONObject salida = new JSONObject()
                                .put("res", resultado)
                                .put("evento", msg.getHashEvento())
                                .put("huella", HUELLA);

                        ProtocoloMensaje respuesta = new ProtocoloMensaje(
                            (short) 2,
                            (short) 5,
                            msg.getHuella(),
                            msg.getHashEvento(),
                            salida.toString()
                        );
                        respuesta.enviar(out);

                        System.out.println("DIV (" + n1 + " / " + n2 + ") = " + resultado);
                    } catch (Exception ex) {
                        System.err.println("Error procesando solicitud: " + ex.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            System.err.println("Error en Célula-Servidor: " + e.getMessage());
        }
    }
}