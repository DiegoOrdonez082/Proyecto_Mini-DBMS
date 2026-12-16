/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Archivos;

/**
 *
 * @author PC
 */
public class Campo {
    private String nombre;
    private String tipo; // Entero, decimal, texto, fecha y booleano por minimo.
    private int longitudMaxima = -1; // -1 si no aplica; no es texto
    private boolean obligatorio;
    private String valorDefecto = ""; // Se va convertir de string al tipo indicado
    private int id = -1; // El identificador del campo
    
    public Campo() {
        
    }

    public String getNombre() {
        return nombre;
    }

    public void setNombre(String nombre) {
        this.nombre = nombre;
    }

    public String getTipo() {
        return tipo;
    }

    public void setTipo(String tipo) {
        this.tipo = tipo;
    }

    public int getLongitudMaxima() {
        return longitudMaxima;
    }

    public void setLongitudMaxima(int longitudMaxima) {
        this.longitudMaxima = longitudMaxima;
    }

    public boolean isObligatorio() {
        return obligatorio;
    }

    public void setObligatorio(boolean obligatorio) {
        this.obligatorio = obligatorio;
    }

    public String getValorDefecto() {
        return valorDefecto;
    }

    public void setValorDefecto(String valorDefecto) {
        this.valorDefecto = valorDefecto;
    }
    
    @Override
    public boolean equals(Object otroCampo) {
        if (otroCampo == null) {
            return false;
        }

        if (otroCampo.getClass() != this.getClass()) {
            return false;
        }
        
        Campo otroCampoCast = (Campo) otroCampo;
        if (!this.nombre.equals(otroCampoCast.nombre)
                || !this.tipo.equals(otroCampoCast.tipo)
                || this.longitudMaxima != otroCampoCast.longitudMaxima
                || this.obligatorio != otroCampoCast.obligatorio
                || !this.valorDefecto.equals(otroCampoCast.valorDefecto)
                || this.id != otroCampoCast.id) {
            return false;
        }
        
        return true;
    }
    
    public boolean dentroMismoEsquema(Campo nuevoCampo) {
        if (nuevoCampo == null) {
            return false;
        }
        
        if (!this.tipo.equals(nuevoCampo.tipo)
                || this.longitudMaxima != nuevoCampo.longitudMaxima
                || this.obligatorio != nuevoCampo.obligatorio
                || this.id != nuevoCampo.id) {
            return false;
        }
        
        return true;
    }

    public int getId() {
        return id;
    }

    public void setId(int id) {
        this.id = id;
    }
    
    
}
