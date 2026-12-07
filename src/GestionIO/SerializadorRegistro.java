/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import Archivos.*;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.Vector;

/**
 *
 * @author PC
 */
public class SerializadorRegistro {

    private Vector<Campo> campos;

    public SerializadorRegistro(Vector<Campo> campos) {
        this.campos = campos;
    }
    
    // Cantidad de bytes necesarios para el bitmap: manejo de campos no obligatorios
    private int longitudBitmap() {
        return (campos.size() + 7) / 8;
        // 1 campo => un byte como empiezo
    }
    
    // Comprueba que los campos obligatorios tengan valor
    private void validarDatos(Vector<Object> datos) {

        if (datos.size() != campos.size()) {
            throw new IllegalArgumentException("Cantidad de datos incorrecta.");
        }

        for (int i = 0; i < campos.size(); i++) {
            if (campos.get(i).isObligatorio() && datos.get(i) == null) {
                throw new IllegalArgumentException("El campo " + campos.get(i).getNombre() + " es obligatorio.");
            }
        }
    }
    
    private byte[] crearBitmap(Vector<Object> datos) {
        byte[] bitmap = new byte[longitudBitmap()];

        for (int i = 0; i < datos.size(); i++) {
            if (datos.get(i) == null) {
                bitmap[i / 8] |= (byte) (1 << (i % 8));
            }
        }

        return bitmap;
    }
    
    private boolean esNulo(byte[] bitmap, int indice) {
        return (bitmap[indice / 8] & (1 << (indice % 8))) != 0;
    }

    public byte[] serializar(Registro registro) throws IOException {
        ByteArrayOutputStream buffer
                = new ByteArrayOutputStream();

        DataOutputStream salida
                = new DataOutputStream(buffer);

        Vector<Object> datos = registro.getDatos();

        if (datos.size() != campos.size()) {
            throw new IllegalArgumentException(
                    "Cantidad de datos incorrecta"
            );
        }
        
        validarDatos(datos);

        // Escribir el bitmap para campos no obligatorios
        byte[] bitmap = crearBitmap(datos);

        salida.write(bitmap);

        for (int i = 0; i < campos.size(); i++) {
            Object dato = datos.get(i);
            
            if (dato == null) {
                continue;
            }
            
            Campo campo = campos.get(i);

            switch (campo.getTipo()) {
                case "Texto": {
                    byte[] texto = ((String) dato).getBytes(StandardCharsets.UTF_8);

                    salida.writeInt(texto.length);
                    salida.write(texto);
                    break;
                }
                
                case "Entero": {
                    salida.writeInt((Integer) dato);
                    break;
                }
                
                case "Decimal": {
                    salida.writeDouble((Double) dato);
                    break;
                }
                
                case "Booleano": {
                    salida.writeBoolean((Boolean) dato);
                    break;
                }
                
                case "Fecha": {
                    salida.writeLong(((LocalDate) dato).toEpochDay());
                    break;
                }
            }
        }

        salida.flush();

        return buffer.toByteArray();
    }

    public Registro deserializar(byte[] bytes) throws IOException {
        ByteArrayInputStream buffer = new ByteArrayInputStream(bytes);
        DataInputStream entrada = new DataInputStream(buffer);

        Vector<Object> datos = new Vector<>();
        
        // Leer el bitmap para campos no obligatorios
        byte[] bitmap = new byte[longitudBitmap()];

        entrada.readFully(bitmap);

        for (int i = 0; i < campos.size(); i++) {
            Campo campo = campos.get(i);
            
            // Si el bit es 1, es nulo y el valor del registro no lo posee, el campo era no obligatorio.
            if (esNulo(bitmap, i)) {
                if (campo.isObligatorio()) {
                    throw new IOException("Un campo obligatorio contiene NULL: " + campo.getNombre());
                }

                datos.add(null);
                continue;
            }
            
            switch (campo.getTipo()) {
                case "Texto":
                    int longitud = entrada.readInt();

                    if (longitud < 0 || longitud > entrada.available()) {
                        throw new IOException("Longitud inválida.");
                    }

                    byte[] texto = new byte[longitud];

                    entrada.readFully(texto);

                    datos.add(new String(texto, StandardCharsets.UTF_8));
                    break;

                case "Entero":
                    datos.add(entrada.readInt());
                    break;

                case "Decimal":
                    datos.add(entrada.readDouble());
                    break;

                case "Booleano":
                    datos.add(entrada.readBoolean());
                    break;

                case "Fecha":
                    datos.add(LocalDate.ofEpochDay(entrada.readLong()));
                    break;
            }
        }

        if (entrada.available() != 0) {
            throw new IOException("Bytes sobrantes en el registro.");
        }

        return new Registro(datos);
    }

    public int calcularLongitud(Registro registro) {
        int longitud = 0;
        
        // El bitmap siempre forma parte del registro:
        longitud += longitudBitmap();

        Vector<Object> datos = registro.getDatos();

        validarDatos(datos);

        for (int i = 0; i < campos.size(); i++) {
            Object dato = datos.get(i);
            
            // Los valores nulos no ocupan espacio adicional:
            if (dato == null) {
                continue;
            }
            
            Campo campo = campos.get(i);

            switch (campo.getTipo()) {
                case "Texto":
                    longitud += 4 + Archivo.longitudDe((String) dato);
                    break;

                case "Entero":
                    longitud += 4;
                    break;

                case "Decimal":
                    longitud += 8;
                    break;

                case "Booleano":
                    longitud += 1;
                    break;

                case "Fecha":
                    longitud += 8;
                    break;
            }
        }

        return longitud;
    }
    
    public void setCampos(Vector<Campo> campos) {
        this.campos = campos;
    }
}
