/*
 * Click nbfs://nbhost/SystemFileSystem/Templates/Licenses/license-default.txt to change this license
 */

/*
autores 
ROSA MARIA PEREA MICOLTA 
EDER SANTIAGO MOSQUERA 
*/
package com.mycompany.parcialcpu;

import java.awt.*;
import java.util.*;
import java.util.List;
import javax.swing.*;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;

public class ParcialCPU extends JFrame {

    // =========================================================================
    // 1. MODELO: PROCESO (PCB), BLOQUE GANTT Y SNAPSHOT (PASO A PASO)
    // =========================================================================
    static class Proceso {
        String pid;
        double llegada, rafagaTotal, rafagaRestante, ioDuracion;
        int prioridadOriginal, prioridadActual, nivelMLFQ;
        double tiempoEsperaParaAging = 0;
        double primerCPU = -1, tiempoFin = -1;
        String estado = "NUEVO";

        Proceso(String pid, double llegada, double rafagaTotal, double ioDuracion, int prioridad) {
            this.pid = pid;
            this.llegada = llegada;
            this.rafagaTotal = rafagaTotal;
            this.rafagaRestante = rafagaTotal;
            this.ioDuracion = ioDuracion;
            this.prioridadOriginal = prioridad;
            this.prioridadActual = prioridad;
            this.nivelMLFQ = 0;
        }

        Proceso copiar() {
            Proceso p = new Proceso(pid, llegada, rafagaTotal, ioDuracion, prioridadOriginal);
            p.rafagaRestante = this.rafagaRestante;
            p.prioridadActual = this.prioridadActual;
            p.nivelMLFQ = this.nivelMLFQ;
            p.tiempoEsperaParaAging = this.tiempoEsperaParaAging;
            p.primerCPU = this.primerCPU;
            p.tiempoFin = this.tiempoFin;
            p.estado = this.estado;
            return p;
        }

        double getTurnaround() { return tiempoFin >= 0 ? (tiempoFin - llegada) : 0; }
        double getEspera()     { return tiempoFin >= 0 ? (getTurnaround() - rafagaTotal) : 0; }
        double getRespuesta()  { return primerCPU >= 0 ? (primerCPU - llegada) : 0; }
    }

    static class BloqueGantt {
        String pid;
        double inicio, fin;
        BloqueGantt(String pid, double inicio, double fin) {
            this.pid = pid; this.inicio = inicio; this.fin = fin;
        }
    }

    static class Snapshot {
        double reloj;
        String politica, evento, decision, justificacion;
        String nuevos, listos, cpu, colaES, dispositivoES, terminados;
        List<BloqueGantt> ganttHastaAhora = new ArrayList<>();
        List<Proceso> tablaProcesos = new ArrayList<>();
    }

    // =========================================================================
    // 2. MOTOR DE SIMULACIÓN (POLÍTICAS: FCFS, SJF, SRTF, RR, PRIO, HRRN, MLFQ)
    // =========================================================================
    static List<Proceso> cargarEscenario(String nombre) {
        List<Proceso> lista = new ArrayList<>();
        if (nombre.contains("Convoy")) {
            lista.add(new Proceso("P1", 0, 24, 0, 1));
            lista.add(new Proceso("P2", 0, 3, 0, 1));
            lista.add(new Proceso("P3", 0, 3, 0, 1));
        } else if (nombre.contains("Inanición")) {
            lista.add(new Proceso("P5", 0, 10, 0, 5));
            for (int t = 0; t <= 30; t += 2) {
                lista.add(new Proceso("P_t" + t, t, 1, 0, 1));
            }
        } else {
            lista.add(new Proceso("P1", 0, 8, 0, 2));
            lista.add(new Proceso("P2", 1, 4, 0, 1));
            lista.add(new Proceso("P3", 2, 9, 0, 4));
            lista.add(new Proceso("P4", 3, 5, 0, 3));
        }
        return lista;
    }

    static List<Snapshot> ejecutarMotor(
            List<Proceso> entrada, String politica, double quantumRR,
            double costoCS, double agingUT, double[] mlfqQs, double mlfqBoost, double limiteT) {

        List<Proceso> procesos = new ArrayList<>();
        for (Proceso p : entrada) procesos.add(p.copiar());
        procesos.sort(Comparator.comparingDouble(p -> p.llegada));

        List<Snapshot> historial = new ArrayList<>();
        List<BloqueGantt> gantt = new ArrayList<>();
        List<Proceso> listos = new ArrayList<>();
        List<Proceso> terminados = new ArrayList<>();

        Proceso actual = null;
        double t = 0.0, quantumRestante = quantumRR;
        double proximoBoost = (mlfqBoost > 0) ? mlfqBoost : Double.MAX_VALUE;
        int idxLlegada = 0;
        boolean primeraEjecucion = true;
        double maxTiempo = (limiteT > 0) ? limiteT : 2000.0;

        while (t < maxTiempo && (idxLlegada < procesos.size() || !listos.isEmpty() || actual != null)) {
            List<String> eventos = new ArrayList<>();

            while (idxLlegada < procesos.size() && procesos.get(idxLlegada).llegada <= t + 1e-9) {
                Proceso p = procesos.get(idxLlegada++);
                p.estado = "LISTO";
                listos.add(p);
                eventos.add("Llegada de " + p.pid + " (ráfaga=" + (int) p.rafagaTotal + ", prio=" + p.prioridadActual + ")");
            }

            if (politica.equals("MLFQ") && t >= proximoBoost - 1e-9) {
                for (Proceso p : listos) p.nivelMLFQ = 0;
                if (actual != null) actual.nivelMLFQ = 0;
                eventos.add("Boost periódico MLFQ (todos a cola 0)");
                proximoBoost += mlfqBoost;
            }

            boolean apropiativa = politica.equals("SRTF") || politica.equals("Prioridades (Apropiativo)");
            if (actual != null && apropiativa && !listos.isEmpty()) {
                Proceso mejor = elegirMejor(listos, politica, t);
                boolean cambiar = (politica.equals("SRTF") && mejor.rafagaRestante < actual.rafagaRestante - 1e-9)
                        || (politica.equals("Prioridades (Apropiativo)") && mejor.prioridadActual < actual.prioridadActual);
                if (cambiar) {
                    actual.estado = "LISTO";
                    listos.add(actual);
                    eventos.add("Desalojo de " + actual.pid + " por " + mejor.pid);
                    actual = null;
                    if (costoCS > 0) {
                        gantt.add(new BloqueGantt("CS", t, t + costoCS));
                        t += costoCS;
                    }
                }
            }

            String decision, justificacion;
            if (actual == null && !listos.isEmpty()) {
                actual = elegirMejor(listos, politica, t);
                listos.remove(actual);
                actual.estado = "EJECUTANDO";
                if (actual.primerCPU < 0) actual.primerCPU = t;

                if (politica.equals("Round Robin")) quantumRestante = quantumRR;
                else if (politica.equals("MLFQ")) quantumRestante = mlfqQs[Math.min(actual.nivelMLFQ, mlfqQs.length - 1)];

                decision = "Despachado " + actual.pid + " a CPU.";
                justificacion = explicarSeleccion(politica, actual, t);
            } else if (actual != null) {
                decision = "Continúa " + actual.pid + " en CPU.";
                justificacion = actual.pid + " sigue ejecutando (restante=" + fmt(actual.rafagaRestante) + ").";
            } else {
                decision = "CPU en reposo (IDLE).";
                justificacion = "No hay procesos listos en este instante.";
            }

            if (primeraEjecucion || !eventos.isEmpty()) {
                historial.add(crearSnapshot(t, politica, String.join("; ", eventos),
                        decision, justificacion, procesos, idxLlegada, listos, actual, terminados, gantt));
                primeraEjecucion = false;
            }

            double sigLlegada = (idxLlegada < procesos.size()) ? procesos.get(idxLlegada).llegada : Double.MAX_VALUE;
            double delta = Double.MAX_VALUE;
            if (actual != null) {
                delta = Math.min(delta, actual.rafagaRestante);
                if (politica.equals("Round Robin") || politica.equals("MLFQ")) delta = Math.min(delta, quantumRestante);
            }
            if (sigLlegada < Double.MAX_VALUE) delta = Math.min(delta, sigLlegada - t);
            if (politica.equals("MLFQ") && proximoBoost < Double.MAX_VALUE) delta = Math.min(delta, proximoBoost - t);
            if (delta <= 0 || delta == Double.MAX_VALUE) break;

            if (actual != null) {
                gantt.add(new BloqueGantt(actual.pid, t, t + delta));
                actual.rafagaRestante -= delta;
                quantumRestante -= delta;
            } else {
                gantt.add(new BloqueGantt("IDLE", t, t + delta));
            }

            if (agingUT > 0) {
                for (Proceso p : listos) {
                    p.tiempoEsperaParaAging += delta;
                    while (p.tiempoEsperaParaAging >= agingUT) {
                        p.tiempoEsperaParaAging -= agingUT;
                        if (p.prioridadActual > 0) p.prioridadActual--;
                    }
                }
            }
            t += delta;

            if (actual != null) {
                if (actual.rafagaRestante <= 1e-9) {
                    actual.rafagaRestante = 0;
                    actual.tiempoFin = t;
                    actual.estado = "TERMINADO";
                    terminados.add(actual);
                    String finMsg = "Finaliza " + actual.pid + " en t=" + fmt(t);
                    actual = null;
                    if (costoCS > 0 && (!listos.isEmpty() || idxLlegada < procesos.size())) {
                        gantt.add(new BloqueGantt("CS", t, t + costoCS));
                        t += costoCS;
                    }
                    historial.add(crearSnapshot(t, politica, finMsg,
                            "Liberado PCB de proceso finalizado.", "Proceso completó su ráfaga.",
                            procesos, idxLlegada, listos, actual, terminados, gantt));
                } else if ((politica.equals("Round Robin") || politica.equals("MLFQ")) && quantumRestante <= 1e-9) {
                    if (politica.equals("MLFQ") && actual.nivelMLFQ < mlfqQs.length - 1) actual.nivelMLFQ++;
                    actual.estado = "LISTO";
                    listos.add(actual);
                    String expMsg = "Expira quantum de " + actual.pid;
                    actual = null;
                    if (costoCS > 0) {
                        gantt.add(new BloqueGantt("CS", t, t + costoCS));
                        t += costoCS;
                    }
                    historial.add(crearSnapshot(t, politica, expMsg,
                            "Reencolado por fin de quantum.", "Rotación justa de CPU.",
                            procesos, idxLlegada, listos, actual, terminados, gantt));
                }
            }
        }

        historial.add(crearSnapshot(t, politica, "Simulación completada",
                "Todos los procesos procesados.", "Métricas finales calculadas.",
                procesos, idxLlegada, listos, actual, terminados, gantt));
        return historial;
    }

    static Proceso elegirMejor(List<Proceso> listos, String politica, double t) {
        switch (politica) {
            case "SJF": return Collections.min(listos, Comparator.comparingDouble(p -> p.rafagaTotal));
            case "SRTF": return Collections.min(listos, Comparator.comparingDouble(p -> p.rafagaRestante));
            case "Prioridades (No Apropiativo)":
            case "Prioridades (Apropiativo)": return Collections.min(listos, Comparator.comparingInt(p -> p.prioridadActual));
            case "HRRN": return Collections.max(listos, Comparator.comparingDouble(p -> ((Math.max(0, t - p.llegada)) + p.rafagaTotal) / p.rafagaTotal));
            case "MLFQ": return Collections.min(listos, Comparator.comparingInt(p -> p.nivelMLFQ));
            default: return listos.get(0);
        }
    }

    static String explicarSeleccion(String pol, Proceso p, double t) {
        switch (pol) {
            case "SRTF": return "SRTF elige a " + p.pid + " por menor tiempo restante (" + fmt(p.rafagaRestante) + " u.t.).";
            case "SJF": return "SJF elige a " + p.pid + " por menor ráfaga total (" + fmt(p.rafagaTotal) + " u.t.).";
            case "FCFS": return "FCFS elige a " + p.pid + " por orden de llegada.";
            case "Round Robin": return "Round Robin despacha a " + p.pid + " desde el frente de la cola.";
            case "HRRN": return "HRRN elige a " + p.pid + " por mayor tasa de respuesta.";
            case "MLFQ": return "MLFQ elige a " + p.pid + " desde la cola Nivel " + p.nivelMLFQ + ".";
            default: return pol + " elige a " + p.pid + " por prioridad (" + p.prioridadActual + ").";
        }
    }

    static Snapshot crearSnapshot(double reloj, String pol, String ev, String dec, String just,
            List<Proceso> todos, int idxLleg, List<Proceso> listos, Proceso cpu, List<Proceso> term, List<BloqueGantt> gantt) {
        Snapshot s = new Snapshot();
        s.reloj = reloj; s.politica = pol;
        s.evento = ev.isEmpty() ? "—" : ev; s.decision = dec; s.justificacion = just;

        List<String> n = new ArrayList<>();
        for (int i = idxLleg; i < todos.size(); i++) n.add(todos.get(i).pid);
        s.nuevos = n.isEmpty() ? "(ninguno)" : String.join(", ", n);

        List<String> l = new ArrayList<>();
        for (Proceso p : listos) l.add(p.pid);
        s.listos = l.isEmpty() ? "(vacía)" : String.join(", ", l);

        s.cpu = (cpu == null) ? "(libre)" : cpu.pid;
        s.colaES = "(vacía)"; s.dispositivoES = "(libre)";

        List<String> tm = new ArrayList<>();
        for (Proceso p : term) tm.add(p.pid);
        s.terminados = tm.isEmpty() ? "(ninguno)" : String.join(", ", tm);

        for (BloqueGantt b : gantt) s.ganttHastaAhora.add(new BloqueGantt(b.pid, b.inicio, b.fin));
        for (Proceso p : todos) s.tablaProcesos.add(p.copiar());
        return s;
    }

    // =========================================================================
    // 3. COMPONENTE GRÁFICO: DIAGRAMA DE GANTT
    // =========================================================================
    static class GanttPanel extends JPanel {
        List<BloqueGantt> bloques;
        double relojActual = 0, maxTiempo = 26;
        Map<String, Color > colores = new HashMap<>();

        GanttPanel() {
            setBackground(Color.WHITE);
            setPreferredSize(new Dimension(800, 90));
            colores.put("P1", new Color(102, 178, 255));
            colores.put("P2", new Color(102, 204, 153));
            colores.put("P3", new Color(255, 178, 102));
            colores.put("P4", new Color(204, 153, 255));
            colores.put("P5", new Color(255, 102, 102));
            colores.put("CS", new Color(190, 190, 190));
            colores.put("IDLE", new Color(240, 240, 240));
        }

        void actualizar(List<BloqueGantt> b, double r, double m) {
            this.bloques = b; this.relojActual = r; this.maxTiempo = Math.max(m, 1.0);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g;
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

            int padX = 25, topY = 12, barH = 42, width = getWidth() - 2 * padX;
            g2.setColor(new Color(245, 247, 252));
            g2.fillRect(padX, topY, width, barH);
            g2.setColor(new Color(180, 185, 195));
            g2.drawRect(padX, topY, width, barH);

            if (bloques != null) {
                for (BloqueGantt b : bloques) {
                    int x1 = padX + (int) Math.round((b.inicio / maxTiempo) * width);
                    int x2 = padX + (int) Math.round((b.fin / maxTiempo) * width);
                    int w = Math.max(1, x2 - x1);
                    g2.setColor(colores.computeIfAbsent(b.pid, k -> new Color(
                            120 + Math.abs(k.hashCode() % 110), 140 + Math.abs((k.hashCode() / 3) % 90), 200)));
                    g2.fillRect(x1, topY, w, barH);
                    g2.setColor(Color.DARK_GRAY);
                    g2.drawRect(x1, topY, w, barH);
                    if (w >= 20) {
                        g2.setFont(new Font("SansSerif", Font.BOLD, 11));
                        FontMetrics fm = g2.getFontMetrics();
                        g2.setColor(Color.BLACK);
                        g2.drawString(b.pid, x1 + (w - fm.stringWidth(b.pid)) / 2, topY + (barH + fm.getAscent()) / 2 - 2);
                    }
                }
            }

            g2.setFont(new Font("SansSerif", Font.PLAIN, 10));
            g2.setColor(Color.DARK_GRAY);
            for (int i = 0; i <= 10; i++) {
                double val = (maxTiempo / 10.0) * i;
                int x = padX + (int) Math.round((val / maxTiempo) * width);
                g2.drawLine(x, topY + barH, x, topY + barH + 4);
                String lbl = (val == (int) val) ? String.valueOf((int) val) : String.format("%.1f", val);
                g2.drawString(lbl, x - g2.getFontMetrics().stringWidth(lbl) / 2, topY + barH + 16);
            }

            int xr = padX + (int) Math.round((relojActual / maxTiempo) * width);
            g2.setColor(Color.RED);
            g2.setStroke(new BasicStroke(2f));
            g2.drawLine(xr, topY - 4, xr, topY + barH + 6);
            g2.setFont(new Font("SansSerif", Font.BOLD, 10));
            String tStr = "t=" + ((relojActual == (int) relojActual) ? String.valueOf((int) relojActual) : String.format("%.1f", relojActual));
            g2.drawString(tStr, Math.max(2, xr - 10), topY + barH + 29);
        }
    }

    // =========================================================================
    // 4. INTERFAZ GRÁFICA PRINCIPAL (SWING)
    // =========================================================================
    private JComboBox<String> cbEscenario, cbPolitica;
    private JTextField txtQuantum, txtCostoCS, txtAging, txtMLFQQs, txtMLFQBoost, txtLimite;
    private JSlider slVelocidad;
    private JLabel lblPaso, lblNuevos, lblListos, lblCPU, lblColaES, lblDispES, lblTerminados;
    private JTextArea txtTrazabilidad;
    private DefaultTableModel modeloTabla;
    private GanttPanel ganttPanel;

    private List<Snapshot> historial;
    private int pasoActual = 0;
    private double maxTiempoTotal = 26.0;
    private javax.swing.Timer timer;

    public ParcialCPU() {
        setTitle("Simulador de Planificación de CPU — Sistemas Operativos");
        setSize(1180, 720);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(6, 6));

        construirUI();
        ejecutarSimulacion();
    }

    private void construirUI() {
        JPanel norte = new JPanel(new BorderLayout(4, 4));
        norte.setBorder(BorderFactory.createEmptyBorder(4, 6, 0, 6));

        JPanel panelConfig = new JPanel(new GridLayout(2, 1, 4, 4));
        panelConfig.setBorder(new TitledBorder("Configuración de Escenario y Política"));

        JPanel fila1 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        cbEscenario = new JComboBox<>(new String[]{
            "Fase A — SRTF / Round Robin (Carga A)",
            "Fase A — Convoy (FCFS vs SJF)",
            "Fase C — Inanición (Prioridades)"
        });
        cbPolitica = new JComboBox<>(new String[]{
            "SRTF", "FCFS", "SJF", "Round Robin",
            "Prioridades (No Apropiativo)", "Prioridades (Apropiativo)", "HRRN", "MLFQ"
        });
        JButton btnCargar = new JButton("Cargar JSON...");
        JButton btnEjecutar = new JButton("Ejecutar Simulación");
        btnEjecutar.addActionListener(e -> ejecutarSimulacion());
        btnCargar.addActionListener(e -> JOptionPane.showMessageDialog(this, "Función opcional para lectura de JSON en modo batch."));

        fila1.add(new JLabel("Escenario:")); fila1.add(cbEscenario);
        fila1.add(btnCargar);
        fila1.add(new JLabel("Política:")); fila1.add(cbPolitica);
        fila1.add(Box.createHorizontalStrut(240)); fila1.add(btnEjecutar);

        JPanel fila2 = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 2));
        txtQuantum = new JTextField("4.0", 4); txtCostoCS = new JTextField("0.0", 4);
        txtAging = new JTextField("", 4); txtMLFQQs = new JTextField("2,4,8", 5);
        txtMLFQBoost = new JTextField("20.0", 4); txtLimite = new JTextField("", 4);

        fila2.add(new JLabel("Quantum (RR):")); fila2.add(txtQuantum);
        fila2.add(new JLabel("Costo CS:")); fila2.add(txtCostoCS);
        fila2.add(new JLabel("Aging (u.t.):")); fila2.add(txtAging);
        fila2.add(new JLabel("MLFQ Qs:")); fila2.add(txtMLFQQs);
        fila2.add(new JLabel("MLFQ Boost:")); fila2.add(txtMLFQBoost);
        fila2.add(new JLabel("Límite t:")); fila2.add(txtLimite);

        panelConfig.add(fila1); panelConfig.add(fila2);

        JPanel panelControles = new JPanel(new BorderLayout());
        panelControles.setBorder(BorderFactory.createEtchedBorder());
        JPanel botones = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 3));
        JButton bIni = new JButton("|< Inicio"), bAnt = new JButton("< Anterior");
        JButton bPlay = new JButton("▶ Reproducir"), bSig = new JButton("Siguiente >"), bFin = new JButton("Final >|");
        slVelocidad = new JSlider(100, 1500, 600);
        slVelocidad.setPreferredSize(new Dimension(130, 22));

        bIni.addActionListener(e -> mostrarPaso(0));
        bAnt.addActionListener(e -> mostrarPaso(Math.max(0, pasoActual - 1)));
        bSig.addActionListener(e -> mostrarPaso(Math.min(historial.size() - 1, pasoActual + 1)));
        bFin.addActionListener(e -> mostrarPaso(historial.size() - 1));
        bPlay.addActionListener(e -> togglePlay(bPlay));

        botones.add(bIni); botones.add(bAnt); botones.add(bPlay); botones.add(bSig); botones.add(bFin);
        botones.add(Box.createHorizontalStrut(15)); botones.add(new JLabel("Velocidad (ms):")); botones.add(slVelocidad);

        lblPaso = new JLabel("Paso 1 / 1 | Reloj t = 0.00 u.t.  ");
        lblPaso.setFont(new Font("SansSerif", Font.BOLD, 12));
        panelControles.add(botones, BorderLayout.WEST); panelControles.add(lblPaso, BorderLayout.EAST);

        norte.add(panelConfig, BorderLayout.NORTH); norte.add(panelControles, BorderLayout.SOUTH);
        add(norte, BorderLayout.NORTH);

        JPanel centro = new JPanel(new BorderLayout(6, 6));
        centro.setBorder(BorderFactory.createEmptyBorder(0, 6, 0, 6));
        JPanel panelGantt = new JPanel(new BorderLayout());
        panelGantt.setBorder(new TitledBorder("Diagrama de Gantt (progresivo hasta el paso actual)"));
        ganttPanel = new GanttPanel();
        panelGantt.add(ganttPanel, BorderLayout.CENTER);
        centro.add(panelGantt, BorderLayout.NORTH);

        JPanel medio = new JPanel(new GridLayout(1, 2, 8, 6));
        JPanel panelColas = new JPanel(new GridLayout(3, 2, 8, 8));
        panelColas.setBorder(new TitledBorder("Modelo de Colas y Estados en el Instante Actual (Figura 1)"));

        lblNuevos = new JLabel("-"); lblListos = new JLabel("-"); lblCPU = new JLabel("-");
        lblColaES = new JLabel("-"); lblDispES = new JLabel("-"); lblTerminados = new JLabel("-");

        panelColas.add(crearCaja("Procesos Nuevos", lblNuevos, new Color(224, 232, 240)));
        panelColas.add(crearCaja("Cola de Listos (PCB)", lblListos, new Color(216, 232, 252)));
        panelColas.add(crearCaja("CPU (en ejecución)", lblCPU, new Color(212, 245, 224)));
        panelColas.add(crearCaja("Cola de E/S (Bloqueados)", lblColaES, new Color(252, 244, 200)));
        panelColas.add(crearCaja("Dispositivo E/S activo", lblDispES, new Color(255, 236, 208)));
        panelColas.add(crearCaja("Terminados (PCB liberado)", lblTerminados, new Color(235, 220, 248)));

        JPanel panelTraza = new JPanel(new BorderLayout());
        panelTraza.setBorder(new TitledBorder("Trazabilidad y Justificación de la Decisión"));
        txtTrazabilidad = new JTextArea();
        txtTrazabilidad.setEditable(false);
        txtTrazabilidad.setFont(new Font("Monospaced", Font.PLAIN, 12));
        txtTrazabilidad.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        panelTraza.add(new JScrollPane(txtTrazabilidad), BorderLayout.CENTER);

        medio.add(panelColas); medio.add(panelTraza);
        centro.add(medio, BorderLayout.CENTER);
        add(centro, BorderLayout.CENTER);

        JPanel panelTabla = new JPanel(new BorderLayout());
        panelTabla.setBorder(new TitledBorder("Métricas por Proceso y Resumen del Sistema"));
        modeloTabla = new DefaultTableModel(new String[]{"PID", "Llegada", "Ráfaga CPU", "E/S", "Prioridad", "1er CPU", "Fin", "Turnaround", "Espera", "Respuesta"}, 0);
        JTable tabla = new JTable(modeloTabla);
        tabla.setRowHeight(22);
        JScrollPane spTabla = new JScrollPane(tabla);
        spTabla.setPreferredSize(new Dimension(800, 145));
        panelTabla.add(spTabla, BorderLayout.CENTER);
        add(panelTabla, BorderLayout.SOUTH);
    }

    private JPanel crearCaja(String titulo, JLabel contenido, Color fondo) {
        JPanel p = new JPanel(new BorderLayout(2, 2));
        p.setBackground(fondo);
        p.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Color.DARK_GRAY, 1), BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        JLabel t = new JLabel(titulo); t.setFont(new Font("SansSerif", Font.BOLD, 12));
        contenido.setFont(new Font("Monospaced", Font.PLAIN, 12));
        p.add(t, BorderLayout.NORTH); p.add(contenido, BorderLayout.CENTER);
        return p;
    }

    private void ejecutarSimulacion() {
        try {
            if (timer != null && timer.isRunning()) timer.stop();
            String[] qParts = txtMLFQQs.getText().split(",");
            double[] mlfqQs = new double[qParts.length];
            for (int i = 0; i < qParts.length; i++) mlfqQs[i] = parse(qParts[i].trim(), 2.0);

            historial = ejecutarMotor(
                cargarEscenario((String) cbEscenario.getSelectedItem()),
                (String) cbPolitica.getSelectedItem(),
                parse(txtQuantum.getText(), 4.0), parse(txtCostoCS.getText(), 0.0),
                parse(txtAging.getText(), 0.0), mlfqQs,
                parse(txtMLFQBoost.getText(), 20.0), parse(txtLimite.getText(), 0.0)
            );
            maxTiempoTotal = Math.max(historial.get(historial.size() - 1).reloj, 1.0);
            mostrarPaso(0);
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(this, "Error en parámetros: " + ex.getMessage());
        }
    }

    private void mostrarPaso(int idx) {
        if (historial == null || historial.isEmpty()) return;
        pasoActual = idx;
        Snapshot s = historial.get(idx);
        lblPaso.setText(String.format(Locale.US, "Paso %d / %d | Reloj t = %.2f u.t.  ", idx + 1, historial.size(), s.reloj));
        ganttPanel.actualizar(s.ganttHastaAhora, s.reloj, maxTiempoTotal);

        lblNuevos.setText(s.nuevos); lblListos.setText(s.listos); lblCPU.setText(s.cpu);
        lblColaES.setText(s.colaES); lblDispES.setText(s.dispositivoES); lblTerminados.setText(s.terminados);
        txtTrazabilidad.setText(
                "Política activa : " + s.politica + "\n" +
                "Instante actual : t = " + fmt(s.reloj) + " u.t.\n" +
                "Evento(s)       : " + s.evento + "\n" +
                "Decisión CPU    : " + s.decision + "\n" +
                "Justificación   : " + s.justificacion);

        modeloTabla.setRowCount(0);
        double sTAT = 0, sEsp = 0, sResp = 0; int c = 0;
        for (Proceso p : s.tablaProcesos) {
            modeloTabla.addRow(new Object[]{
                p.pid, (int) p.llegada, (int) p.rafagaTotal, (int) p.ioDuracion, p.prioridadActual,
                p.primerCPU >= 0 ? fmt(p.primerCPU) : "—", p.tiempoFin >= 0 ? fmt(p.tiempoFin) : "—",
                p.tiempoFin >= 0 ? fmt(p.getTurnaround()) : "—", p.tiempoFin >= 0 ? fmt(p.getEspera()) : "—",
                p.primerCPU >= 0 ? fmt(p.getRespuesta()) : "—"
            });
            if (p.tiempoFin >= 0) { sTAT += p.getTurnaround(); sEsp += p.getEspera(); sResp += p.getRespuesta(); c++; }
        }
        if (c > 0) modeloTabla.addRow(new Object[]{"PROMEDIO", "", "", "", "", "", "", fmt(sTAT / c), fmt(sEsp / c), fmt(sResp / c)});
    }

    private void togglePlay(JButton btn) {
        if (timer != null && timer.isRunning()) { timer.stop(); btn.setText("▶ Reproducir"); }
        else {
            timer = new javax.swing.Timer(slVelocidad.getValue(), e -> {
                if (pasoActual < historial.size() - 1) mostrarPaso(pasoActual + 1);
                else { timer.stop(); btn.setText("▶ Reproducir"); }
            });
            timer.start(); btn.setText("❚❚ Pausar");
        }
    }

    private static double parse(String t, double def) { return (t == null || t.trim().isEmpty()) ? def : Double.parseDouble(t.trim()); }
    private static String fmt(double v) { return String.format(Locale.US, "%.2f", v); }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new ParcialCPU().setVisible(true));
    }
}