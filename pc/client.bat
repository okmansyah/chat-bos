@echo off
cd /d "%~dp0"
pip install pystray pillow paho-mqtt amqtt -q
start "" pythonw chat_tray.py
