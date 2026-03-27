package ong.up.holamundo.celulas;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class ProtocoloMensaje {
    private short destinatario;
    private short numeroServicio;
    private String huella;
    private String hashEvento;
    private String mensaje;

    public ProtocoloMensaje(short destinatario, short numeroServicio, String huella, String hashEvento, String mensaje) {
        this.destinatario = destinatario;
        this.numeroServicio = numeroServicio;
        this.huella = huella;
        this.hashEvento = hashEvento;
        this.mensaje = mensaje;
    }

    public ProtocoloMensaje(short destinatario, String huella, String hashEvento, String mensaje) {
        this(destinatario, (short) 5, huella, hashEvento, mensaje);
    }

    public void enviar(OutputStream out) throws IOException {
        byte[] huellaBytes = huella.getBytes(StandardCharsets.UTF_8);
        byte[] hashBytes = hashEvento.getBytes(StandardCharsets.UTF_8);
        byte[] mensajeBytes = mensaje.getBytes(StandardCharsets.UTF_8);
        ByteBuffer buffer = ByteBuffer.allocate(2 + 2 + 8 + 2 + hashBytes.length + 4 + mensajeBytes.length);
        buffer.putShort(destinatario);
        buffer.putShort(numeroServicio);
        buffer.put(Arrays.copyOf(huellaBytes, 8));
        buffer.putShort((short) hashBytes.length);
        buffer.put(hashBytes);
        buffer.putInt(mensajeBytes.length);
        buffer.put(mensajeBytes);
        out.write(buffer.array());
        out.flush();
    }

    public static ProtocoloMensaje recibir(InputStream in) throws IOException {
        DataInputStream dataIn = new DataInputStream(in);
        short destinatario = dataIn.readShort();
        short numeroServicio = dataIn.readShort();
        byte[] huellaBytes = new byte[8];
        dataIn.readFully(huellaBytes);
        String huella = new String(huellaBytes, StandardCharsets.UTF_8).trim();
        short longitudHash = dataIn.readShort();
        byte[] hashBytes = new byte[longitudHash];
        dataIn.readFully(hashBytes);
        String hashEvento = new String(hashBytes, StandardCharsets.UTF_8);
        int longitudMensaje = dataIn.readInt();
        byte[] mensajeBytes = new byte[longitudMensaje];
        dataIn.readFully(mensajeBytes);
        String mensaje = new String(mensajeBytes, StandardCharsets.UTF_8);
        return new ProtocoloMensaje(destinatario, numeroServicio, huella, hashEvento, mensaje);
    }

    public short getNumeroServicio() { return numeroServicio; }
    public String getHashEvento() { return hashEvento; }
    public String getMensaje() { return mensaje; }
    public short getDestinatario() { return destinatario; }
    public String getHuella() { return huella; }
}

