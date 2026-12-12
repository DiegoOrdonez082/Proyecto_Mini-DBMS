/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 *
 * @author PC
 */
public class Archivo {

    private RandomAccessFile f;
    private File file;
    private boolean abierto = false;

    public Archivo(File ruta) {
        try {
            f = new RandomAccessFile(ruta, "rw");
            file = ruta;

            abierto = true;
        } catch (FileNotFoundException exception) {
            System.err.println("Error: El archivo no existe. Excepcion: " + exception.getMessage());
        }
    }

    public boolean estaAbierto() {
        return abierto;
    }

    public void buscar(int b) throws IOException {
        revisarAbierto();

        f.seek(b);
    }

    public void escribirByte(char b) throws IOException {
        revisarAbierto();

        f.write((int) b);
    }

    public void escribirEntero16(short entero) throws IOException {
        revisarAbierto();

        f.writeShort(entero);
    }

    public void escribirEntero32(int entero) throws IOException {
        revisarAbierto();

        f.writeInt(entero);
    }

    public void escribirDatos(byte[] datos) throws IOException {
        revisarAbierto();

        f.write(datos);
    }

    public void escribirDatos(String cadena) throws IOException {
        escribirDatos(cadena.getBytes(StandardCharsets.UTF_8));
    }

    public void escribirDatos(String cadena, int cantidadBytes) throws IOException {
        byte[] datos = cadena.getBytes(StandardCharsets.UTF_8);

        if (datos.length > cantidadBytes) {
            throw new IllegalArgumentException("La cadena es demasiado larga.");
        }

        escribirDatos(Arrays.copyOf(datos, cantidadBytes));
    }

    public String leerDatos(int bytes) throws IOException {
        revisarAbierto();

        byte[] datos = new byte[bytes];
        f.readFully(datos);

        return new String(quitarRelleno(datos), StandardCharsets.UTF_8);
    }

    public byte[] leerBytes(int bytes) throws IOException {
        revisarAbierto();

        byte[] datos = new byte[bytes];
        f.readFully(datos);

        return datos;
    }

    public byte leerByte() throws IOException {
        revisarAbierto();

        return f.readByte();
    }

    public short leerEntero16() throws IOException {
        revisarAbierto();

        return f.readShort();
    }

    public int leerEntero32() throws IOException {
        revisarAbierto();

        return f.readInt();
    }

    public void escribirDouble(double valor) throws IOException {
        revisarAbierto();

        f.writeDouble(valor);
    }

    public double leerDouble() throws IOException {
        revisarAbierto();

        return f.readDouble();
    }

    public void truncar() throws IOException {
        revisarAbierto();
        f.setLength(0);
        f.seek(0);
    }

    public void cerrar() throws IOException {
        if (!abierto) {
            return;
        }

        f.close();

        abierto = false;
        f = null;
    }

    public static int longitudDe(String texto) {
        return texto.getBytes(StandardCharsets.UTF_8).length;
    }

    public static byte[] quitarRelleno(byte[] datos) {
        int longitud = datos.length;

        while (longitud > 0 && datos[longitud - 1] == 0x00) {
            longitud--;
        }

        return Arrays.copyOf(datos, longitud);
    }

    public int getPosicion() throws IOException {
        revisarAbierto();

        return (int) f.getFilePointer();
    }

    public String getNombre() {
        if (file != null) {
            return file.getName();
        } else {
            return "ERROR_NOMBRE";
        }
    }

    public File getCarpeta() {
        return (file != null) ? file.getParentFile() : null;
    }

    public int longitudArchivo() {
        return (int) file.length();
    }

    private void revisarAbierto() throws IOException {
        if (!abierto) {
            throw new IOException("Archivo cerrado.");
        }
    }

    public File getFile() {
        return file;
    }
}
