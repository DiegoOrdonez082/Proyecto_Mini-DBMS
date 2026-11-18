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
        archivo.buscar(0);
        archivo.escribirEntero32(archivo.longitudDe(enc.getNombreArchivo()));
        archivo.escribirDatos(enc.getNombreArchivo());
        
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
        Vector<Campo> campos = enc.getCampos();
        archivo.escribirEntero32(campos.size());
        
        for (Campo campo : campos) {
            archivo.escribirEntero32(archivo.longitudDe(campo.getNombre()));
            archivo.escribirDatos(campo.getNombre());
            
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
            
            archivo.escribirEntero32(archivo.longitudDe(campo.getValorDefecto()));
            archivo.escribirDatos(campo.getValorDefecto());
        }
    }
    
    public void escribirSiguiente(int offset, int siguiente) {
        
    }
    
    // Proceso de packing (Ver presentaciones cap. 4, diapositiva 15)
    public String pack(Registro registro) {
        return new String();
    }
}
