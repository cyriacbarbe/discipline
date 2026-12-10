# Retire Discipline du PC : arrêt du programme, lancement avec Windows, lien avec Firefox.
# Le dossier %USERPROFILE%\.discipline (journal, code de liaison) est gardé ; le supprimer à la main si besoin.
Get-CimInstance Win32_Process -Filter "Name='javaw.exe' or Name='java.exe'" |
    Where-Object { $_.CommandLine -like '*discipline-pc.jar*' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Remove-Item -Force -ErrorAction SilentlyContinue (Join-Path ([Environment]::GetFolderPath('Startup')) 'Discipline.lnk')
Remove-Item -Force -ErrorAction SilentlyContinue 'HKCU:\Software\Mozilla\NativeMessagingHosts\discipline'
Write-Host "Discipline retiré (l'extension Firefox se retire dans about:addons)."
