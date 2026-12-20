# Builds build/injector/MinecraftInjector/MinecraftInjector.exe with jpackage (run on Windows, JDK 21+).
# The app image bundles a trimmed runtime that includes jdk.attach, so users need no JDK.
# NOTE: produced and tested only on Windows; it was not run in the Linux CI environment.
$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
& "$root\gradlew.bat" dist
$jdk = if ($env:JAVA_HOME) { $env:JAVA_HOME } else { throw "Set JAVA_HOME to a JDK 21+" }
& "$jdk\bin\jpackage.exe" --type app-image --name MinecraftInjector `
  --input "$root\build\injector" --main-jar MinecraftInjector.jar `
  --main-class com.kindinject.injector.InjectorApp `
  --add-modules java.base,java.desktop,java.management,jdk.attach,java.logging `
  --dest "$root\build\injector-exe" --app-version 0.1.0 `
  --arguments "--agent" --arguments "..\..\agent\MinecraftClientAgent.jar"
Write-Host "EXE: $root\build\injector-exe\MinecraftInjector\MinecraftInjector.exe"
Write-Host "Copy build\agent\MinecraftClientAgent.jar next to it or keep the relative path."
