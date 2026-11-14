/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package GestionIO;
import Archivos.*;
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
    
    public Encabezado leerEncabezado() {
        return new Encabezado();
    }
    
    public int leerSiguiente(int offset) {
        return 0;
    }
    
    public char leerEstado(int offset) {
        return 'A';
    }
    
    public int[] leerHueco(int offset) {
        return new int[]{0, 1, 2}; // (tamaño, siguiente, anterior)
    }
    
    // Proceso de unpacking (leer cap. 4, diapositiva 15)
    public Registro unpack(int offset) {
        return new Registro();
    }
}
