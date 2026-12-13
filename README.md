# NHB — remapeo de botones (v0.2.0)

NHB es una implementación propia de las funciones de **Button Mapper**
(`flar2.homebutton`), pensada para el Galaxy Note 9 (Android 10) **sin root**,
usando **Shizuku**.

## Cómo detecta los botones (mecanismo real, igual que Button Mapper)

Button Mapper **no** usa el servicio de accesibilidad para las teclas. Lanza un
proceso hijo `logcat -s InputReader:D WindowManager:D` y **lee los logs del
sistema**; para poder hacerlo se le concede el permiso `READ_LOGS` vía Shizuku
(por eso en su web pide el paso `adb shell sh /data/data/flar2.homebutton/logcat.sh`).

NHB hace exactamente lo mismo, **pero sin necesitar PC**: ejecuta `logcat`
directamente con **Shizuku (uid 2000)**, que sí puede leer los logs. Después
parsea líneas como:

```
D InputReader: Btn_bixby(0): value=1 when=...      <- pulsacion
D InputReader: Btn_vol_up(0): value=1 when=...     <- pulsacion
D WindowManager: interceptKeyTq keycode=3          <- pulsacion (respaldo)
```

Ese es el motivo de que **funcione el botón Bixby**, cosa que con accesibilidad y
los paquetes Bixby desactivados no era posible.

## Botones soportados

Inicio, Atrás, Recientes, Volumen +, Volumen −, **Bixby**, Cámara, Encendido.
Cada uno con **3 gestos**: 1 toque, 2 toques y pulsación larga.

## Acciones

- **Navegación:** Atrás, Inicio, Recientes, Última app, Pantalla dividida
- **Multimedia:** Play/Pausa, Siguiente, Anterior, Volumen ±
- **Sistema:** **Encender linterna / Apagar linterna / Alternar**, Captura de
  pantalla, Rotar, Bloquear rotación, Apagar pantalla, Menú de apagado,
  Silenciar / Vibrar / Con sonido, No molestar ON/OFF, Bluetooth, WiFi, Brillo ±
- **Abrir:** una app, una URL, cámara, Ajustes
- **Avanzado:** Asistente de voz, Cerrar app, Comando shell, Enviar broadcast

## Linterna

Control por Camera2 con `PARTIAL_WAKE_LOCK` mientras está encendida, para que
**no se apague sola** con la pantalla apagada. La app incluye un panel
"Probar linterna" para comprobar Encender/Apagar sin configurar nada.

## Corrección importante de la versión anterior (0.1.x)

La v0.1.x usaba accesibilidad y ejecutaba las acciones **de forma bloqueante en
el hilo de entrada** (incluido `waitFor` de comandos shell). Eso producía un
**cuelgue del dispositivo**. Solución en la v0.2.0:

- Se elimina por completo la vía de accesibilidad.
- Las acciones se ejecutan **siempre en un hilo propio**.
- Los comandos shell se lanzan **sin esperar** su salida.

## Compilación

GitHub Actions (`.github/workflows/build.yml`) genera el artefacto `NHB-APK`,
firmado con el keystore propio para que sea actualizable con `pm install -r`.