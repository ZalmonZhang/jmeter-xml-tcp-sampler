# Builds the plugin against a local Apache JMeter installation without Maven.
#
# Example:
#   .\build.ps1 -JmeterHome "C:\apache-jmeter-5.6.3" -JdkHome "C:\Program Files\Java\jdk-21"
#   .\build.ps1 -JmeterHome $env:JMETER_HOME -Install
#
# JMETER_HOME and JAVA_HOME are used when the parameters are omitted.

[CmdletBinding()]
param(
    [string]$JmeterHome = $env:JMETER_HOME,
    [string]$JdkHome = $env:JAVA_HOME,
    [switch]$Install
)

$ErrorActionPreference = 'Stop'

$Root = Split-Path -Parent $MyInvocation.MyCommand.Path
if (-not $JmeterHome) {
    throw 'JmeterHome is required. Pass -JmeterHome or set JMETER_HOME.'
}
if (-not $JdkHome) {
    $javacCommand = Get-Command javac -ErrorAction SilentlyContinue
    if ($javacCommand) {
        $JdkHome = Split-Path -Parent (Split-Path -Parent $javacCommand.Source)
    }
}
if (-not $JdkHome) {
    throw 'JdkHome is required. Pass -JdkHome or set JAVA_HOME.'
}

$JmeterHome = (Resolve-Path $JmeterHome).Path
$JdkHome = (Resolve-Path $JdkHome).Path
$Javac = Join-Path $JdkHome 'bin\javac.exe'
$Jar = Join-Path $JdkHome 'bin\jar.exe'
$CoreJar = Join-Path $JmeterHome 'lib\ext\ApacheJMeter_core.jar'
$RsyntaxJar = Join-Path $JmeterHome 'lib\rsyntaxtextarea-*.jar'

if (-not (Test-Path $Javac)) {
    throw "javac not found at $Javac"
}
if (-not (Test-Path $CoreJar)) {
    throw "ApacheJMeter_core.jar not found under $JmeterHome\lib\ext"
}
if (-not (Get-ChildItem $RsyntaxJar -ErrorAction SilentlyContinue)) {
    throw "rsyntaxtextarea jar not found under $JmeterHome\lib"
}

$versionLine = Select-String -Path (Join-Path $Root 'pom.xml') -Pattern '<version>([^<]+)</version>' |
    Select-Object -First 1
if (-not $versionLine) {
    throw 'Unable to read the project version from pom.xml'
}
$Version = [regex]::Match($versionLine.Line, '<version>([^<]+)</version>').Groups[1].Value

$BuildDir = Join-Path $Root 'build'
$ClassesDir = Join-Path $BuildDir 'classes'
$JarFile = Join-Path $BuildDir "jmeter-xml-tcp-sampler-$Version.jar"
$Manifest = Join-Path $BuildDir 'MANIFEST.MF'

if (Test-Path $BuildDir) {
    Remove-Item -Recurse -Force $BuildDir
}
New-Item -ItemType Directory -Force -Path $ClassesDir | Out-Null

$sources = @(Get-ChildItem (Join-Path $Root 'src\main\java') -Recurse -Filter '*.java' |
    ForEach-Object { $_.FullName })
if ($sources.Count -eq 0) {
    throw 'No Java sources found.'
}

$classpath = "$JmeterHome\lib\*;$JmeterHome\lib\ext\*"
$javacVersion = & $Javac -version 2>&1
$major = 8
if ($javacVersion -match 'javac\s+(?:1\.)?(\d+)') {
    $major = [int]$Matches[1]
}
$compat = if ($major -ge 9) { @('--release', '8') } else { @('-source', '8', '-target', '8') }

$javacArgs = @('-encoding', 'UTF-8') + $compat + @('-classpath', $classpath, '-d', $ClassesDir) + $sources
& $Javac @javacArgs
if ($LASTEXITCODE -ne 0) {
    throw "javac failed with exit code $LASTEXITCODE"
}

$resources = Join-Path $Root 'src\main\resources'
if (Test-Path $resources) {
    Copy-Item (Join-Path $resources '*') $ClassesDir -Recurse -Force
}

@(
    'Manifest-Version: 1.0',
    'Implementation-Title: JMeter XML TCP Sampler',
    "Implementation-Version: $Version",
    'Implementation-Vendor: ZalmonZhang',
    ''
) | Set-Content -Path $Manifest -Encoding ASCII

& $Jar cfm $JarFile $Manifest -C $ClassesDir .
if ($LASTEXITCODE -ne 0) {
    throw "jar failed with exit code $LASTEXITCODE"
}

Write-Host "Built $JarFile"
if ($Install) {
    $dest = Join-Path $JmeterHome 'lib\ext'
    Copy-Item $JarFile $dest -Force
    Write-Host "Installed to $dest"
}