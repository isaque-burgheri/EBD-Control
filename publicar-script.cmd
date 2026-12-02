@echo off
rem Atalho para publicar-script.ps1: este PC bloqueia scripts .ps1 soltos, então o .cmd chama o PowerShell
rem só para este arquivo, sem mudar a política de segurança do sistema.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0publicar-script.ps1" %*
