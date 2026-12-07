/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Archivos;

import java.util.Vector;

/**
 *
 * @author PC
 */
public class Registro {
    private Vector<Object> datos;
    
    public Registro() {
        
    }
    
    public Registro(Vector<Object> datos) {
        this.datos = datos;
    }

    public Vector<Object> getDatos() {
        return datos;
    }

    public void setDatos(Vector<Object> datos) {
        this.datos = datos;
    }
    
    
}
