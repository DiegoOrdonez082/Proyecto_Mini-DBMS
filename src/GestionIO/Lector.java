/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;

import Archivos.*;
import java.io.IOException;
import java.util.Vector;

/**
 *
 * @author PC
 */
public class Lector {

    private Archivo archivo;

    public Lector(Archivo file) {
        if (file == null) {
            throw new IllegalArgumentException("Archivo no puede ser nulo.");
        }

        archivo = file;
    }

    public Archivo getArchivo() {
        return archivo;
    }

    public Encabezado leerEncabezado() throws IOException {
        Encabezado enc = new Encabezado();

        archivo.buscar(0);
        archivo.leerEntero32(); // Desplazarse 4 bytes del tamaño del encabezado

        enc.setNombreArchivo(archivo.leerDatos(64));

        // Metadata
        enc.setLlavePrimaria(archivo.leerEntero32());
        Encabezado.REUTILIZACION reutilizacion = Encabezado.REUTILIZACION.BEST_FIT;
        char charReutilizacion = (char) archivo.leerByte();

        switch (charReutilizacion) {
            case 'B': {
                reutilizacion = Encabezado.REUTILIZACION.BEST_FIT;
                break;
            }
            case 'F': {
                reutilizacion = Encabezado.REUTILIZACION.FIRST_FIT;
                break;
            }
            case 'W': {
                reutilizacion = Encabezado.REUTILIZACION.WORST_FIT;
                break;
            }
            default: {
                throw new IOException("Error: Politica de reutilización posiblemente corrupto");
            }
        }

        enc.setPoliticaAvail(reutilizacion);
        enc.setCabeza(archivo.leerEntero32());

        enc.setRegistrosActivos(archivo.leerEntero32());
        enc.setRegistrosEliminados(archivo.leerEntero32());
        enc.setBytesLibres(archivo.leerEntero32());

        int cantidadCampos = archivo.leerEntero32();
        Vector<Campo> campos = new Vector<>();

        for (int i = 0; i < cantidadCampos; ++i) {
            Campo campo = new Campo();

            campo.setId(archivo.leerEntero32());
            campo.setNombre(archivo.leerDatos(48));

            String tipoCodificado = "";
            for (int c = 0; c < 3; ++c) {
                tipoCodificado += (char) archivo.leerByte();
            }

            String tipo = "";
            switch (tipoCodificado) {
                case "ENT": {
                    tipo = "Entero";
                    break;
                }
                case "DCM": {
                    tipo = "Decimal";
                    break;
                }
                case "TXT": {
                    tipo = "Texto";
                    break;
                }
                case "FCH": {
                    tipo = "Fecha";
                    break;
                }
                case "BLN": {
                    tipo = "Booleano";
                    break;
                }
                default: {
                    throw new IOException("Error: El tipo de un campo está posiblemente corrupto.");
                }
            }

            campo.setTipo(tipo);

            campo.setLongitudMaxima(archivo.leerEntero32());
            campo.setObligatorio(archivo.leerByte() != 0);

            campo.setValorDefecto(archivo.leerDatos(128));
            campos.add(campo);
        }

        enc.setCampos(campos);

        // Metadata del arbol B
        enc.setOrdenArbol(archivo.leerEntero32());
        enc.setIndiceUnico(archivo.leerByte() != 0);
        enc.setNombreArchivoIndice(archivo.leerDatos(64));
        
        enc.setSiguienteIdCampo(archivo.leerEntero32());
        
        return enc;
    }

    public int leerLongitudEncabezado() {
        try {
            archivo.buscar(0);
            return archivo.leerEntero32();
        } catch (IOException ex) {
            System.err.println("Error inesperado al leer la longitud del encabezado.");
        }
        return -1;
    }

    public int leerSiguiente(int offset) throws IOException {
        archivo.buscar(offset + 3);
        return archivo.leerEntero16();
    }

    public char leerEstado(int offset) throws IOException {
        archivo.buscar(offset + 2);
        return (char) archivo.leerByte();
    }

    public int[] leerHueco(int offset) throws IOException {
        int[] datos = new int[3];
        archivo.buscar(offset);
        datos[0] = archivo.leerEntero16();
        archivo.buscar(offset + 3);
        datos[1] = archivo.leerEntero32();
        datos[2] = archivo.leerEntero32();
        return datos; // (tamaño, siguiente, anterior)
    }
    
    public int leerTamanioBloque(int offset) throws IOException {
        archivo.buscar(offset);
        return archivo.leerEntero16();
    }
    
    public int contarHuecos() throws IOException {
        Encabezado encLeido = leerEncabezado();
        int actual = encLeido.getCabeza();
        int longitudArchivo = archivo.longitudArchivo();
        
        int huecos = 0;
        
        while (actual != -1) {
            ++huecos;
            archivo.buscar(actual + 3);
            actual = archivo.leerEntero32();
            
            if (huecos > longitudArchivo / 13) {
                return -1;
            }
        }
        
        return huecos;
    }
}
