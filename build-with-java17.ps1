# Script para Build con Java 17

# Configurar JAVA_HOME temporalmente para esta sesión
$env:JAVA_HOME = "C:\Program Files\Java\jdk-17"
$env:PATH = "$env:JAVA_HOME\bin;$env:PATH"

# Verificar versión de Java
Write-Host "Verificando versión de Java..." -ForegroundColor Green
java -version

# Detener daemons de Gradle
Write-Host "`nDeteniendo Gradle daemons..." -ForegroundColor Green
.\gradlew.bat --stop

# Limpiar proyecto
Write-Host "`nLimpiando proyecto..." -ForegroundColor Green
.\gradlew.bat clean --no-daemon

# Build APK
Write-Host "`nBuilding APK..." -ForegroundColor Green
.\gradlew.bat assembleDebug --no-daemon

Write-Host "`n✅ Build completado!" -ForegroundColor Green
Write-Host "APK ubicada en: app\build\outputs\apk\debug\app-debug.apk" -ForegroundColor Cyan
