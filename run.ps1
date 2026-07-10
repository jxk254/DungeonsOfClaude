# Launch the roguelike using JDK 21.
$ErrorActionPreference = "Stop"
$jdk = if ($env:ROGUELIKE_JDK) { $env:ROGUELIKE_JDK } else { "C:\Tools\Java\jdk-21.0.2" }

if (-not (Test-Path "target\ascii-roguelike.jar")) {
    Write-Host "Building the game first..."
    $env:JAVA_HOME = $jdk
    mvn -q clean package
}

& "$jdk\bin\java.exe" -jar "target\ascii-roguelike.jar"
