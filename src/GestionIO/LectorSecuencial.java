/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import java.io.EOFException;
import java.io.IOException;
import java.nio.ByteBuffer;

/**
 *
 * @author PC
 */
public class LectorSecuencial {

    private final Archivo archivo;
    private final byte[] buffer;
    private final int longitudArchivo;

    private int posicion;
    private int limite;

    private int posicionLogica;

    public LectorSecuencial(Archivo archivo, int tamBuffer) {
        if (archivo == null) {
            throw new IllegalArgumentException("Archivo no puede ser null.");
        }

        this.archivo = archivo;
        this.buffer = new byte[tamBuffer];
        this.longitudArchivo = archivo.longitudArchivo();
        this.limite = 0;
    }

    private boolean recargar() throws IOException {
        int restantes = longitudArchivo - posicionLogica;

        if (restantes <= 0) {
            return false;
        }

        int cantidad = (int) Math.min(buffer.length, restantes);

        byte[] datos = archivo.leerBytes(cantidad);

        System.arraycopy(datos, 0, buffer, 0, cantidad);

        posicion = 0;
        limite = cantidad;

        return true;
    }

    public int leerByte() throws IOException {
        if (posicion >= limite) {
            if (!recargar()) {
                return -1;
            }
        }

        posicionLogica++;

        return buffer[posicion++] & 0xFF;
    }

    public byte[] leerBytes(int cantidad) throws IOException {
        if (cantidad < 0) {
            throw new IllegalArgumentException("La cantidad de bytes no puede ser negativa.");
        }

        if (cantidad > longitudArchivo - posicionLogica) {
            throw new EOFException("Se trato de leer mas de lo que resta del archivo.");
        }

        byte[] resultado = new byte[cantidad];

        int copiados = 0;

        while (copiados < cantidad) {
            if (posicion >= limite) {
                if (!recargar()) {
                    throw new EOFException("El buffer ha llegado al fin del archivo.");
                }
            }

            int disponibles = limite - posicion;

            int porCopiar = Math.min(cantidad - copiados, disponibles);

            System.arraycopy(buffer, posicion, resultado, copiados, porCopiar);

            posicion += porCopiar;
            copiados += porCopiar;
            posicionLogica += porCopiar;
        }

        return resultado;
    }

    public void posicionar(int offset) throws IOException {
        if (offset < 0 || offset > longitudArchivo) {
            throw new IllegalArgumentException("Offset inválido.");
        }

        archivo.buscar(offset);

        posicionLogica = offset;
        posicion = 0;
        limite = 0;
    }

    public int leerInt() throws IOException {
        return ByteBuffer.wrap(leerBytes(4)).getInt();
    }

    public short leerShort() throws IOException {
        return ByteBuffer.wrap(leerBytes(2)).getShort();
    }

    public int getPosicion() {
        return posicionLogica;
    }
}
