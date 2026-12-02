@echo off
rem Membuka port 1883 (MQTT Chat Bos) di Windows Firewall. Perlu izin Administrator.
fltmc >nul 2>&1 || (
  powershell -NoProfile -Command "Start-Process -FilePath '%~f0' -Verb RunAs"
  exit /b
)
netsh advfirewall firewall delete rule name="Chat Bos MQTT" >nul 2>&1
netsh advfirewall firewall add rule name="Chat Bos MQTT" dir=in action=allow protocol=TCP localport=1883 profile=any
echo.
echo Port 1883 sudah dibuka. HP sekarang bisa tersambung ke laptop ini.
pause
