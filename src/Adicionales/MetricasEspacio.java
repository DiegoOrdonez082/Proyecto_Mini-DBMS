/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

/**
 *
 * @author PC
 */
public class MetricasEspacio {
    private long tamanioTotal;
    private int registrosActivos;
    private int cantidadHuecos;
    private long bytesLibres;
    private long huecoMasGrande;
    private double porcentajeFragmentacion;
    private double porcentajeEspacioLibre;

    public long getTamanioTotal() {
        return tamanioTotal;
    }

    public void setTamanioTotal(long tamanioTotal) {
        this.tamanioTotal = tamanioTotal;
    }

    public int getRegistrosActivos() {
        return registrosActivos;
    }

    public void setRegistrosActivos(int registrosActivos) {
        this.registrosActivos = registrosActivos;
    }

    public int getCantidadHuecos() {
        return cantidadHuecos;
    }

    public void setCantidadHuecos(int cantidadHuecos) {
        this.cantidadHuecos = cantidadHuecos;
    }

    public long getBytesLibres() {
        return bytesLibres;
    }

    public void setBytesLibres(long bytesLibres) {
        this.bytesLibres = bytesLibres;
    }

    public long getHuecoMasGrande() {
        return huecoMasGrande;
    }

    public void setHuecoMasGrande(long huecoMasGrande) {
        this.huecoMasGrande = huecoMasGrande;
    }

    public double getPorcentajeFragmentacion() {
        return porcentajeFragmentacion;
    }

    public void setPorcentajeFragmentacion(double porcentajeFragmentacion) {
        this.porcentajeFragmentacion = porcentajeFragmentacion;
    }

    public double getPorcentajeEspacioLibre() {
        return porcentajeEspacioLibre;
    }

    public void setPorcentajeEspacioLibre(double porcentajeEspacioLibre) {
        this.porcentajeEspacioLibre = porcentajeEspacioLibre;
    }
}
