param([switch]$SkipTests)

$ErrorActionPreference = 'Stop'
$projectRoot = [IO.Path]::GetFullPath($PSScriptRoot)
$buildRoot = Join-Path $projectRoot 'build'

# Select javac/java/jar from the same JDK, even when PATH points at Oracle shims.
if ($env:JAVA_HOME -and (Test-Path -LiteralPath (Join-Path $env:JAVA_HOME 'bin/javac.exe'))) {
    $jdkRoot = $env:JAVA_HOME
} else {
    # Java writes these informational settings to stderr. Windows PowerShell 5
    # treats redirected stderr as error records, even when Java exits successfully.
    $savedPreference = $ErrorActionPreference
    try {
        $ErrorActionPreference = 'Continue'
        $settings = & java -XshowSettings:properties -version 2>&1
        $javaExitCode = $LASTEXITCODE
    } finally {
        $ErrorActionPreference = $savedPreference
    }
    if ($javaExitCode -ne 0) { throw 'Java was not found. Install JDK 21 or newer.' }
    $homeLine = $settings | ForEach-Object { "$_" } | Where-Object { $_ -match '^\s*java\.home\s*=' } | Select-Object -First 1
    if (-not $homeLine) { throw 'Could not locate the Java installation. Set JAVA_HOME to a JDK.' }
    $jdkRoot = ($homeLine -split '=', 2)[1].Trim()
}
$compiler = Join-Path $jdkRoot 'bin/javac.exe'
$javaTool = Join-Path $jdkRoot 'bin/java.exe'
$jarTool = Join-Path $jdkRoot 'bin/jar.exe'
foreach ($tool in @($compiler, $javaTool, $jarTool)) {
    if (-not (Test-Path -LiteralPath $tool)) { throw "Missing JDK tool: $tool" }
}

$classes = Join-Path $buildRoot 'classes'
$testClasses = Join-Path $buildRoot 'test-classes'
# Preserve packaged games (one may still be running); clear only compiled classes.
if ((Test-Path -LiteralPath $buildRoot) -and
    ((Get-Item -LiteralPath $buildRoot).Attributes -band [IO.FileAttributes]::ReparsePoint)) {
    throw 'Refusing to use a linked build directory.'
}
foreach ($generatedDirectory in @($classes, $testClasses)) {
    if (Test-Path -LiteralPath $generatedDirectory) {
        $resolvedDirectory = (Resolve-Path -LiteralPath $generatedDirectory).Path
        if ($resolvedDirectory -ne [IO.Path]::GetFullPath($generatedDirectory) -or
            -not $resolvedDirectory.StartsWith($projectRoot + [IO.Path]::DirectorySeparatorChar, [StringComparison]::OrdinalIgnoreCase)) {
            throw 'Refusing to clear a generated directory outside the project.'
        }
        if ((Get-Item -LiteralPath $generatedDirectory).Attributes -band [IO.FileAttributes]::ReparsePoint) {
            throw 'Refusing to clear a linked generated directory.'
        }
        Remove-Item -LiteralPath $generatedDirectory -Recurse -Force
    }
}
New-Item -ItemType Directory -Force -Path $classes, $testClasses | Out-Null
$sources = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/main/java') -Recurse -Filter '*.java' | Sort-Object FullName | ForEach-Object { $_.FullName })
Write-Host 'Compiling for Java 21...'
& $compiler --release 21 -encoding UTF-8 -Xlint:all -Werror -d $classes @sources
if ($LASTEXITCODE -ne 0) { throw 'Java compilation failed.' }

if (-not $SkipTests) {
    $tests = @(Get-ChildItem -LiteralPath (Join-Path $projectRoot 'src/test/java') -Recurse -Filter '*.java' | Sort-Object FullName | ForEach-Object { $_.FullName })
    & $compiler --release 21 -encoding UTF-8 -Xlint:all -Werror -cp $classes -d $testClasses @tests
    if ($LASTEXITCODE -ne 0) { throw 'Test compilation failed.' }
    & $javaTool -cp "$classes;$testClasses" edu.project.cardgame.BattleTests
    if ($LASTEXITCODE -ne 0) { throw 'Behavioral tests failed.' }
}

# Copy background music files into the compiled audio package.
$audioSource = Join-Path $projectRoot 'src/main/java/edu/project/cardgame/audio'
$audioDest = Join-Path $classes 'edu/project/cardgame/audio'

if (Test-Path -LiteralPath $audioSource) {
    New-Item -ItemType Directory -Force -Path $audioDest | Out-Null
    Copy-Item "$audioSource\*.wav" -Destination $audioDest -Force
}

$jarPath = Join-Path $buildRoot 'card-game-adventure.jar'
& $jarTool --create --file $jarPath --main-class edu.project.cardgame.app.Main -C $classes .
if ($LASTEXITCODE -ne 0) { throw 'JAR packaging failed.' }
Write-Host "Built: $jarPath"
Write-Host 'Run: java -jar build/card-game-adventure.jar'
