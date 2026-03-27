package ong.up.holamundo.sistema;

public class Main {
    public static void main(String[] args) {
        new NodoServidor(31011).iniciar();
        new NodoManager("config.txt");
    }
}
