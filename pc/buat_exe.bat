@echo off
cd /d "%~dp0"
rem Pakai Python yang sama dengan pythonw (yang dipakai Chat Bos), bukan Python Espressif
for /f "delims=" %%p in ('powershell -NoProfile -Command "Split-Path (Get-Command pythonw).Source"') do set "PYDIR=%%p"
set "PY=%PYDIR%\python.exe"
echo Python: %PY%
echo [1/3] Memasang PyInstaller...
"%PY%" -m pip install pystray pillow paho-mqtt amqtt pyinstaller -q
echo [2/3] Membuat ChatBos.exe (1-2 menit)...
"%PY%" -m PyInstaller --onefile --noconsole --name ChatBos --icon chat.ico --hidden-import pystray._win32 --collect-submodules amqtt --copy-metadata amqtt chat_tray.py
if not exist dist\ChatBos.exe (echo GAGAL membuat exe. & pause & exit /b)
copy /y dist\ChatBos.exe . >nul
echo [3/3] Membuat ikon Desktop...
powershell -NoProfile -Command "$s=(New-Object -ComObject WScript.Shell).CreateShortcut([Environment]::GetFolderPath('Desktop')+'\Chat Bos.lnk'); $s.TargetPath='%~dp0ChatBos.exe'; $s.Arguments=''; $s.WorkingDirectory='%~dp0'; $s.Save()"
echo.
echo Selesai! ChatBos.exe ada di folder ini, ikon Desktop sudah diperbarui.
pause
