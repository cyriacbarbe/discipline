# Installe Discipline sur ce PC (à relancer après chaque ./construire.sh) :
# programme dans %USERPROFILE%\.discipline\programme, lancé avec Windows,
# hôte de messagerie native déclaré à Firefox. Rien n'empêche de le retirer :
# desinstaller.ps1 fait l'inverse (choix de l'utilisateur : pas de verrou).
param(
    [string]$Jdk = "C:\Users\user\android-outils\jdk-17.0.20.1+1"
)
$ErrorActionPreference = 'Stop'
$base = Join-Path $env:USERPROFILE '.discipline'
$prog = Join-Path $base 'programme'
$jar = Join-Path $prog 'discipline-pc.jar'
$source = Join-Path $PSScriptRoot 'build\discipline-pc.jar'
if (-not (Test-Path $source)) { throw "Lance d'abord pc/construire.sh : $source manque." }
if (-not (Test-Path "$Jdk\bin\javaw.exe")) { throw "Java introuvable dans $Jdk" }

# Un exemplaire qui tourne tient le jar ouvert : on l'arrête le temps de copier.
Get-CimInstance Win32_Process -Filter "Name='javaw.exe' or Name='java.exe'" |
    Where-Object { $_.CommandLine -like '*discipline-pc.jar*' } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force }
Start-Sleep -Milliseconds 500

New-Item -ItemType Directory -Force $prog | Out-Null
Copy-Item $source $jar -Force

# Hôte de messagerie native : Firefox lance ce .bat et lui parle par l'entrée/sortie standard.
$bat = Join-Path $prog 'hote.bat'
Set-Content -Encoding ascii $bat "@echo off`r`n`"$Jdk\bin\java.exe`" -jar `"$jar`" hote"
$manifeste = Join-Path $prog 'discipline.json'
@{
    name = 'discipline'
    description = 'Discipline : relie Firefox au programme du PC'
    path = $bat
    type = 'stdio'
    allowed_extensions = @('discipline@discipline-garant.vercel.app')
} | ConvertTo-Json | ForEach-Object { [IO.File]::WriteAllText($manifeste, $_) }  # sans BOM : Firefox le refuserait
$cle = 'HKCU:\Software\Mozilla\NativeMessagingHosts\discipline'
New-Item -Force $cle | Out-Null
Set-Item $cle -Value $manifeste

# Lancement avec Windows : un raccourci dans le dossier Démarrage.
$demarrage = [Environment]::GetFolderPath('Startup')
$lien = (New-Object -ComObject WScript.Shell).CreateShortcut((Join-Path $demarrage 'Discipline.lnk'))
$lien.TargetPath = "$Jdk\bin\javaw.exe"
$lien.Arguments = "-jar `"$jar`""
$lien.WorkingDirectory = $prog
$lien.Description = 'Discipline : limites du téléphone appliquées au PC'
$lien.Save()

Start-Process -FilePath "$Jdk\bin\javaw.exe" -ArgumentList "-jar `"$jar`"" -WorkingDirectory $prog
Write-Host "Discipline installé : icône près de l'horloge, lancé à chaque démarrage de Windows."
