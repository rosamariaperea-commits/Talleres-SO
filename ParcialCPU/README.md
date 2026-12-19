# Simulador de Planificación de CPU — Sistemas Operativos

Proyecto correspondiente al **Segundo Parcial** de la materia de **Sistemas Operativos**. Es un simulador interactivo paso a paso desarrollado en **Java Swing (Apache NetBeans)** que permite visualizar el ciclo de vida de los procesos, las colas de estados, el diagrama de Gantt progresivo, la justificación de cada decisión y las métricas de desempeño bajo distintas políticas de planificación de CPU.

---

## Tabla de Contenidos
1. [Características principales](#características-principales)
2. [Políticas de planificación implementadas](#políticas-de-planificación-implementadas)
3. [Estructura del repositorio](#estructura-del-repositorio)
4. [Requisitos y ejecución en Apache NetBeans](#requisitos-y-ejecución-en-apache-netbeans)
5. [Formato del archivo de entrada (Modo Batch / JSON)](#formato-del-archivo-de-entrada-modo-batch--json)
6. [Resultados de validación](#resultados-de-validación)
7. [Integrantes](#integrantes)

---

## Características principales
* **Motor dirigido por eventos:** El reloj de simulación avanza dinámicamente según el próximo evento (llegada de proceso, fin de ráfaga, expiración de *quantum* o *boost* periódico de MLFQ).
* **Reproducción paso a paso:** Controles interactivos (`|< Inicio`, `< Anterior`, `▶ Reproducir`, `Siguiente >`, `Final >|`) y selector de velocidad para inspeccionar el estado del sistema en cada instante.
* **Diagrama de Gantt progresivo:** Representación gráfica por colores de cada proceso y línea vertical roja (`t=...`) que marca el instante actual.
* **Modelo de colas y trazabilidad:** Visualización de los estados (*Nuevos, Listos, CPU, Cola de E/S, Dispositivo E/S, Terminados*) junto con el registro del evento y la justificación de la política.
* **Métricas en tiempo real:** Cálculo por proceso y en promedio de *Turnaround*, *Espera*, *Respuesta*, *Throughput* y *Utilización de CPU*.
* **Control de inanición y sobrecarga:** Parámetros configurables para *Costo de cambio de contexto (CS)*, *Envejecimiento (Aging)* y *MLFQ Boost*.

---

## Políticas de planificación implementadas
| Política | Tipo | Criterio de selección |
| :--- | :--- | :--- |
| **FCFS** | No apropiativo | Orden de llegada a la cola de listos. |
| **SJF** | No apropiativo | Menor ráfaga total de CPU. |
| **SRTF** | Apropiativo | Menor tiempo restante de ejecución. |
| **Round Robin (RR)** | Apropiativo | Turnos circulares con *quantum* configurable. |
| **Prioridades** | No apropiativo / Apropiativo | Menor número indica mayor prioridad (incluye *Aging*). |
| **HRRN** | No apropiativo | Mayor tasa de respuesta: `(espera + ráfaga) / ráfaga`. |
| **MLFQ** | Apropiativo | 3 colas multinivel con democión por quantum agotado y *boost* periódico. |

---

## Estructura del repositorio
```text
├── src/
│   └── main/java/com/mycompany/parcialcpu/
│       └── ParcialCPU.java          # Código fuente completo (Modelo, Motor, Gantt e Interfaz)
├── docs/
│   └── Informe_Tecnico_Segundo_Parcial_SO.docx
├── pruebas/
│   └── carga_a.json                 # Ejemplo de entrada para modo batch
├── capturas/                        # Diagramas de Gantt y capturas del simulador
├── pom.xml                          # Configuración Maven del proyecto
└── README.md
```

---

## Requisitos y ejecución en Apache NetBeans
* **Java JDK:** Versión 8 o superior (recomendado JDK 17 / 21).
* **IDE:** Apache NetBeans.

### Pasos para ejecutar
1. Clona o descarga este repositorio:
   ```bash
   git clone [https://github.com/rosamariaperea-commits/Talleres-SO.git](https://github.com/rosamariaperea-commits/Talleres-SO.git)
   ```
2. Abre **Apache NetBeans** y selecciona **File → Open Project...**, luego elige la carpeta del proyecto `ParcialCPU`.
3. En el panel izquierdo (*Projects*), ubica el archivo `ParcialCPU.java` dentro de `Source Packages → com.mycompany.parcialcpu`.
4. Ejecuta el proyecto presionando **`F6`** (*Run Project*) o **`Shift + F6`** (*Run File*).

---

## Formato del archivo de entrada (Modo Batch / JSON)
El simulador utiliza la siguiente estructura JSON para definir escenarios de prueba personalizados:

```json
{
  "escenario": "Fase A — Carga A",
  "quantum": 4.0,
  "costoCambioContexto": 0.0,
  "aging": 0.0,
  "mlfqQuantums": [2, 4, 8],
  "mlfqBoost": 20.0,
  "procesos": [
    { "pid": "P1", "llegada": 0, "rafaga": 8, "io": 0, "prioridad": 2 },
    { "pid": "P2", "llegada": 1, "rafaga": 4, "io": 0, "prioridad": 1 },
    { "pid": "P3", "llegada": 2, "rafaga": 9, "io": 0, "prioridad": 4 },
    { "pid": "P4", "llegada": 3, "rafaga": 5, "io": 0, "prioridad": 3 }
  ]
}
```

---

## Resultados de validación
| Escenario | Procesos `(llegada, ráfaga)` | Política | Turnaround Prom. | Espera Prom. |
| :--- | :--- | :--- | :---: | :---: |
| **Convoy** | P1(0,24), P2(0,3), P3(0,3) | FCFS | 27.00 | 17.00 |
| **Convoy** | P1(0,24), P2(0,3), P3(0,3) | SJF | 13.00 | 3.00 |
| **Carga A** | P1(0,8), P2(1,4), P3(2,9), P4(3,5) | SRTF | 13.00 | 6.50 |
| **Carga A** | P1(0,8), P2(1,4), P3(2,9), P4(3,5) | Round Robin (q=4) | 18.25 | 11.75 |

---

