# =====================================================================
# Reglas de R8/ProGuard para NHB (v0.8.0)
# =====================================================================
# Se invoca Shizuku.newProcess POR REFLEXION (no es publico en la API 13.1.5).
# Si R8 lo renombra o lo elimina, la app deja de poder leer /dev/input y el
# boton Bixby deja de funcionar. Por eso se conservan enteras las librerias
# de Shizuku.
-keep class rikka.shizuku.** { *; }
-keep class moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# Nuestras clases se acceden por nombre desde el manifiesto (Application,
# Activity y el servicio de accesibilidad): no renombrar.
-keep class com.dref.nhb.NhbApp { *; }
-keep class com.dref.nhb.MainActivity { *; }
-keep class com.dref.nhb.KeysAccessibilityService { *; }
# Cualquier subclase de AccessibilityService debe conservarse (el sistema la
# instancia por nombre desde el manifiesto).
-keep class * extends android.accessibilityservice.AccessibilityService { *; }
