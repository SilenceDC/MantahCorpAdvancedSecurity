$ErrorActionPreference = 'Stop'
$GradleVersion = '9.2.1'
$ToolsRoot = Join-Path $env:LOCALAPPDATA 'MantahCorpBuildTools'
$GradleRoot = Join-Path $ToolsRoot "gradle-$GradleVersion"
$GradleExe = Join-Path $GradleRoot 'bin\gradle.bat'
$ZipPath = Join-Path $ToolsRoot "gradle-$GradleVersion-bin.zip"

if (-not (Get-Command java -ErrorAction SilentlyContinue) -or -not (Get-Command javac -ErrorAction SilentlyContinue)) {
    throw 'Java 21 JDK was not found. Install a Java 21 JDK and reopen PowerShell.'
}
$JavaVersion = (& java -version 2>&1 | Out-String)
$JavacVersion = (& javac -version 2>&1 | Out-String)
if ($JavaVersion -notmatch 'version "21\.' -or $JavacVersion -notmatch 'javac 21\.') {
    throw "Java 21 is required. Detected java: $JavaVersion`nDetected javac: $JavacVersion"
}

# Prefer a matching system Gradle installation; otherwise use a project-local build-tools copy.
$GradleCommand = Get-Command gradle -ErrorAction SilentlyContinue
$UseSystemGradle = $false
if ($GradleCommand) {
    $SystemGradleVersion = (& gradle --version 2>&1 | Out-String)
    if ($SystemGradleVersion -match "Gradle $([regex]::Escape($GradleVersion))") {
        $UseSystemGradle = $true
    }
}

if (-not $UseSystemGradle) {
    New-Item -ItemType Directory -Force -Path $ToolsRoot | Out-Null
    if (-not (Test-Path $GradleExe)) {
        Write-Host "Downloading Gradle $GradleVersion..." -ForegroundColor Cyan
        try {
            Invoke-WebRequest -Uri "https://services.gradle.org/distributions/gradle-$GradleVersion-bin.zip" -OutFile $ZipPath
            Expand-Archive -LiteralPath $ZipPath -DestinationPath $ToolsRoot -Force
            Remove-Item -LiteralPath $ZipPath -Force
        } catch {
            throw "Could not download Gradle $GradleVersion. Check your internet connection, or install Gradle $GradleVersion and rerun this script. Original error: $($_.Exception.Message)"
        }
    }
    if (-not (Test-Path $GradleExe)) {
        throw "Gradle executable was not found at $GradleExe"
    }
    $GradleExeToRun = $GradleExe
} else {
    $GradleExeToRun = 'gradle'
}

Write-Host 'Building Mantah Corp: Advanced Security...' -ForegroundColor Cyan
& $GradleExeToRun --no-daemon clean build
if ($LASTEXITCODE -ne 0) {
    throw "Gradle build failed with exit code $LASTEXITCODE. Scroll up to the first compiler/dependency error."
}

$BuiltJar = Join-Path $PSScriptRoot 'build\libs\mantahcorptech-0.1.0-alpha1.jar'
if (-not (Test-Path $BuiltJar)) {
    throw "Gradle reported success but the expected JAR was not found: $BuiltJar"
}
$Dist = Join-Path $PSScriptRoot 'dist'
New-Item -ItemType Directory -Force -Path $Dist | Out-Null
$OutputJar = Join-Path $Dist 'mantahcorptech-0.1.0-alpha1.jar'
Copy-Item -LiteralPath $BuiltJar -Destination $OutputJar -Force
Write-Host "SUCCESS: $OutputJar" -ForegroundColor Green
