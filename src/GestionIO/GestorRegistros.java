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

// MANEJA EL AVAIL LIST
public class GestorRegistros {
    private static final int TAM_MIN_HUECO = 11; // 2 (tamaño) + 1 (estado) + 4 (siguiente) + 4 (anterior)
    
    private Escritor escritor;
    private Lector lector;
    private Archivo archivo;
    
    public GestorRegistros(Archivo file) {
        if (file == null) {
            throw new IllegalArgumentException("Archivo no puede ser nulo.");
        }
        
        archivo = file;
        escritor = new Escritor(archivo);
        lector = new Lector(archivo);
    }
    
    public void insertarRegistro(Registro registro) {
        
    }
    
    public void eliminarRegistro(int llave) {
        
    }
    
    // No se necesita el anterior ya que el hueco mantiene un espacio para guardar el anterior
    // [tamaño][estado '*'][siguiente][anterior][basura]
    
    public int buscarHueco(Encabezado enc, int necesario) {
        return 0; // offset de hueco elegido
    }
    
    public void quitarDeLista(Encabezado enc, int anterior, int actual) {
        
    }
}
