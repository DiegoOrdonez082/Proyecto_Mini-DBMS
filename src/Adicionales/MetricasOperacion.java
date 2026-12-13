/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 * Click nbfs://nbhost/SystemFileSystem/Templates/Classes/Class.java to edit this template
 */
package Adicionales;

/**
 *
 * @author PC
 */
public class MetricasOperacion {

    private long registrosLeidos;
    private long nodosVisitados;
    private double tiempoEjecucion;
    private int resultadosEncontrados;

    private long inicioTiempo;
    private boolean cronometroActivo;

    public MetricasOperacion() {
        reiniciar();
    }
    
    public MetricasOperacion(MetricasOperacion copia) {
        registrosLeidos = copia.getRegistrosLeidos();
        nodosVisitados = copia.getNodosVisitados();
        tiempoEjecucion = copia.getTiempoEjecucion();
        resultadosEncontrados = copia.getResultadosEncontrados();

        inicioTiempo = copia.inicioTiempo;
        cronometroActivo = copia.cronometroActivo;
    }

    public void reiniciar() {
        registrosLeidos = 0;
        nodosVisitados = 0;
        tiempoEjecucion = 0;
        resultadosEncontrados = 0;

        inicioTiempo = 0;
        cronometroActivo = false;
    }

    // Cronómetro
    public void iniciarTiempo() {
        if (!cronometroActivo) {
            inicioTiempo = System.nanoTime();
            cronometroActivo = true;
        }
    }

    public void detenerTiempo() {
        if (cronometroActivo) {
            long fin = System.nanoTime();

            tiempoEjecucion += (fin - inicioTiempo) / 1_000_000.0;

            cronometroActivo = false;
        }
    }

    // Getters

    public long getRegistrosLeidos() {
        return registrosLeidos;
    }

    public long getNodosVisitados() {
        return nodosVisitados;
    }

    public double getTiempoEjecucion() {
        return tiempoEjecucion;
    }

    public int getResultadosEncontrados() {
        return resultadosEncontrados;
    }

    // Setters

    public void setRegistrosLeidos(long registrosLeidos) {
        this.registrosLeidos = registrosLeidos;
    }

    public void setNodosVisitados(long nodosVisitados) {
        this.nodosVisitados = nodosVisitados;
    }

    public void setResultadosEncontrados(int resultadosEncontrados) {
        this.resultadosEncontrados = resultadosEncontrados;
    }

    // Incrementos

    public void incrementarRegistrosLeidos() {
        registrosLeidos++;
    }

    public void incrementarNodosVisitados() {
        nodosVisitados++;
    }

    public void incrementarResultadosEncontrados() {
        resultadosEncontrados++;
    }

    public void sumarRegistrosLeidos(long cantidad) {
        registrosLeidos += cantidad;
    }

    public void sumarNodosVisitados(long cantidad) {
        nodosVisitados += cantidad;
    }

    public void sumarResultadosEncontrados(int cantidad) {
        resultadosEncontrados += cantidad;
    }
}