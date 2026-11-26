$ErrorActionPreference = "Stop"

$MVNW_VERBOSE = ($env:MVNW_VERBOSE -eq "true")
$MAVEN_PROJECTBASEDIR = $env:MAVEN_BASEDIR
if (-not $MAVEN_PROJECTBASEDIR) {
    $MAVEN_PROJECTBASEDIR = Split-Path -Parent (Split-Path -Parent $PSScriptRoot)
}

$wrapperPropertiesPath = Join-Path $MAVEN_PROJECTBASEDIR ".mvn\wrapper\maven-wrapper.properties"
if (-not (Test-Path $wrapperPropertiesPath)) {
    Write-Error "Cannot find $wrapperPropertiesPath"
    exit 1
}

$distributionUrl = $null
foreach ($line in Get-Content $wrapperPropertiesPath) {
    if ($line -match "^\s*distributionUrl\s*=\s*(.+)$") {
        $distributionUrl = $Matches[1].Trim()
        break
    }
}

if (-not $distributionUrl) {
    Write-Error "distributionUrl not found in $wrapperPropertiesPath"
    exit 1
}

if ($env:MVNW_REPOURL) {
    $distributionUrl = $distributionUrl -replace "^https://repo\.maven\.apache\.org/maven2", $env:MVNW_REPOURL
}

$m2Home = Join-Path $env:USERPROFILE ".m2\wrapper\dists"
$zipName = Split-Path -Leaf $distributionUrl
$distName = $zipName -replace "-bin\.zip$", ""
$distDir = Join-Path $m2Home $distName
$mvnExe = Join-Path $distDir "$distName\bin\mvn.cmd"

if (-not (Test-Path $mvnExe)) {
    if ($MVNW_VERBOSE) { Write-Host "Downloading Maven from $distributionUrl..." }
    New-Item -ItemType Directory -Force -Path $distDir | Out-Null
    $zipPath = Join-Path $distDir $zipName
    [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
    Invoke-WebRequest -Uri $distributionUrl -OutFile $zipPath -UseBasicParsing
    Expand-Archive -Path $zipPath -DestinationPath $distDir -Force
    Remove-Item $zipPath -Force
}

& $mvnExe @args
exit $LASTEXITCODE
