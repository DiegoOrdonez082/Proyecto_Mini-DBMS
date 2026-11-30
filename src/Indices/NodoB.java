/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Indices;

/**
 *
 * @author 50432
 */
public class NodoB {
    int[] llaves;          // [t - 1]
    NodoB[] hijos;         // [t]
    int cantidadLlaves;
    boolean esHoja;
    int t;
    public NodoB(int t, boolean esHoja) {
        this.t = t;
        this.esHoja = esHoja;
        this.llaves = new int[t - 1];
        this.hijos = new NodoB[t];
        this.cantidadLlaves = 0;
    }

    public int buscarEnNodo(int k) {
        
        return 0;
    }

    
    public NodoB buscar(int k, int[] pos) {
       
        return null;
    }

    public void split(int i) {
      
    }

    public void insertarNoLleno(int k) {
       
    }

    public void eliminar(int k) {
       
    }

    public int obtenerPredecesor(int i) {
        
        return 0;
    }

    public int obtenerSucesor(int i) {
      
        return 0;
    }

    public void asegurarMinimo(int i) {
        
    }

    public void prestarIzquierda(int i) {
        
    }

    public void prestarDerecha(int i) {
       
    }

    public void merge(int i) {
      
    }
}
