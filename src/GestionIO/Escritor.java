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
    
    public void escribirEncabezado(Encabezado enc) {
        
    }
    
    public void escribirSiguiente(int offset, int siguiente) {
        
    }
    
    // Proceso de packing (Ver presentaciones cap. 4, diapositiva 15)
    public String pack(Registro registro) {
        return new String();
    }
}
