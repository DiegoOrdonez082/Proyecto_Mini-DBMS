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
public class Escritor {

    private Archivo archivo;

    public Escritor(Archivo file) {
        if (file == null) {
            throw new IllegalArgumentException("Archivo no puede ser nulo.");
        }

        archivo = file;
    }

    public Archivo getArchivo() {
        return archivo;
    }

    // Metodos:
    public void escribirEncabezado(Encabezado enc) throws IOException {
        Vector<Campo> campos = enc.getCampos();

        archivo.buscar(0);
        archivo.escribirEntero32(calcularLongitudEncabezado(campos.size()));
        archivo.escribirDatos(enc.getNombreArchivo(), 64);

        // Metadata
        archivo.escribirEntero32(enc.getLlavePrimaria());

        char byteReutilizacion = 'x';

        switch (enc.getPoliticaAvail()) {
            case Encabezado.REUTILIZACION.BEST_FIT: {
                byteReutilizacion = 'B';
                break;
            }
            case Encabezado.REUTILIZACION.FIRST_FIT: {
                byteReutilizacion = 'F';
                break;
            }
            case Encabezado.REUTILIZACION.WORST_FIT: {
                byteReutilizacion = 'W';
                break;
            }
        }
        archivo.escribirByte(byteReutilizacion);

        archivo.escribirEntero32(enc.getCabeza());

        archivo.escribirEntero32(enc.getRegistrosActivos());
        archivo.escribirEntero32(enc.getRegistrosEliminados());
        archivo.escribirEntero32(enc.getBytesLibres());

        // Definicion de los campos
        archivo.escribirEntero32(campos.size());

        for (Campo campo : campos) {
            archivo.escribirEntero32(campo.getId());
            archivo.escribirDatos(campo.getNombre(), 48);

            String tipo = "XXX";
            switch (campo.getTipo()) {
                case "Entero": {
                    tipo = "ENT";
                    break;
                }
                case "Decimal": {
                    tipo = "DCM";
                    break;
                }
                case "Texto": {
                    tipo = "TXT";
                    break;
                }
                case "Fecha": {
                    tipo = "FCH";
                    break;
                }
                case "Booleano": {
                    tipo = "BLN";
                    break;
                }
            }

            archivo.escribirByte(tipo.charAt(0));
            archivo.escribirByte(tipo.charAt(1));
            archivo.escribirByte(tipo.charAt(2));

            archivo.escribirEntero32(campo.getLongitudMaxima());

            archivo.escribirByte((char) (campo.isObligatorio() ? 1 : 0));

            archivo.escribirDatos(campo.getValorDefecto(), 128);
        }

        // Metadata del arbol B
        archivo.escribirEntero32(enc.getOrdenArbol());
        archivo.escribirByte((char) (enc.getIndiceUnico() ? 1 : 0));
        archivo.escribirDatos(enc.getNombreArchivoIndice(), 64);
        
        archivo.escribirEntero32(enc.getSiguienteIdCampo());
    }

    public void escribirSiguiente(int offset, int siguiente) {

    }

    private static int calcularLongitudEncabezado(int cantidadCampos) {
        return 166 + 188 * cantidadCampos;
        // Bytes del encabezado + Bytes de campo * cantidad de campos
    }
}
