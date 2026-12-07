/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Indices;

/**
 *
 * @author PC
 */
public class Llave implements Comparable<Llave> {

    private Comparable valor;
    private int offset;

    public Llave(Comparable valor, int offset) {
        this.valor = valor;
        this.offset = offset;
    }

    public Comparable getValor() {
        return valor;
    }
    
    public int getOffset() {
        return offset;
    }

    @Override
    public int compareTo(Llave otra) {
        if (!valor.getClass().equals(otra.valor.getClass()))
        throw new IllegalArgumentException(
            "No se pueden comparar llaves de tipos diferentes."
        );
        
        return valor.compareTo(otra.valor);
    }
}