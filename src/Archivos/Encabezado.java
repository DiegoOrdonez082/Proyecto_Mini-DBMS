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
public class Encabezado {
    private String nombreArchivo = null;
    private Vector<Campo> campos = new Vector<>();
    private int llavePrimaria = -1; // Provisional: Se asume que es el indice del campo dentro de campos
    
    // Información sobre indices y arboles se dejaran hasta despues (NUEVO).
    private int ordenArbol = 6;
    private boolean unico = true;
    private String nombreArchivoIndice;
    
    public enum REUTILIZACION{FIRST_FIT, BEST_FIT, WORST_FIT};
    private REUTILIZACION politicaAvail = REUTILIZACION.BEST_FIT; // En el encabezado se representara de manera "F", "B", "W".
    private int cabeza = -1;
    
    private int registrosActivos = 0;
    private int registrosEliminados = 0;
    private int bytesLibres = 0;
    
    public Encabezado() {
        // Los datos se llenarán mediante los setters.
    }

    public String getNombreArchivo() {
        return nombreArchivo;
    }

    public void setNombreArchivo(String nombreArchivo) {
        this.nombreArchivo = nombreArchivo;
    }

    public int getLlavePrimaria() {
        return llavePrimaria;
    }

    public void setLlavePrimaria(int llavePrimaria) {
        this.llavePrimaria = llavePrimaria;
    }

    public REUTILIZACION getPoliticaAvail() {
        return politicaAvail;
    }

    public void setPoliticaAvail(REUTILIZACION politicaAvail) {
        this.politicaAvail = politicaAvail;
    }

    public int getCabeza() {
        return cabeza;
    }

    public void setCabeza(int cabeza) {
        this.cabeza = cabeza;
    }

    public int getRegistrosActivos() {
        return registrosActivos;
    }

    public void setRegistrosActivos(int registrosActivos) {
        this.registrosActivos = registrosActivos;
    }

    public int getRegistrosEliminados() {
        return registrosEliminados;
    }

    public void setRegistrosEliminados(int registrosEliminados) {
        this.registrosEliminados = registrosEliminados;
    }

    public int getBytesLibres() {
        return bytesLibres;
    }

    public void setBytesLibres(int bytesLibres) {
        this.bytesLibres = bytesLibres;
    }

    public Vector<Campo> getCampos() {
        return campos;
    }

    public void setCampos(Vector<Campo> campos) {
        this.campos = campos;
    }
    
    public int getOrdenArbol() {
        return ordenArbol;
    }
    
    public void setOrdenArbol(int orden) {
        this.ordenArbol = orden;
    }
    
    public boolean getIndiceUnico() {
        return unico;
    }
    
    public void setIndiceUnico(boolean unico) {
        this.unico = unico;
    }
    
    public String getNombreArchivoIndice() {
        return nombreArchivoIndice;
    }
    
    public void setNombreArchivoIndice(String nombre) {
        this.nombreArchivoIndice = nombre;
    }
}
