/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Indices;

/**
 *
 * @author PC
 */
public class LlaveNoUnica extends Llave {
    public LlaveNoUnica(Comparable valor, int offset) {
        super(valor, offset);
    }
    
    @Override
    public int compareTo(Llave otra) {
        int resultado = super.compareTo(otra);
        
        if (resultado == 0) {
            return Integer.compare(this.getOffset(), otra.getOffset());
        }
        
        return resultado;
    }
}
