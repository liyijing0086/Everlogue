# Runs the two-stop dialogue acceptance checks with a local JDK and Kotlin compiler.
[CmdletBinding()]
param(
    [string]$KotlinHome = $env:KOTLIN_HOME,
    [string]$JsonJar = $env:ANDROID_JSON_JAR
)

$ErrorActionPreference = 'Stop'
$repo = Split-Path -Parent $PSScriptRoot

if (-not $KotlinHome) {
    $compiler = Get-Command kotlinc -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($compiler) {
        $KotlinHome = Split-Path -Parent (Split-Path -Parent $compiler.Source)
    } else {
        $idePaths = @(
            Join-Path (Split-Path -Qualifier $repo) '\IntelliJ IDEA*\plugins\Kotlin\kotlinc'
            if ($env:ProgramFiles) { Join-Path $env:ProgramFiles 'JetBrains\IntelliJ IDEA*\plugins\Kotlin\kotlinc' }
        )
        $KotlinHome = (Get-Item -Path $idePaths -ErrorAction SilentlyContinue |
            Sort-Object FullName -Descending | Select-Object -First 1).FullName
    }
}
if (-not $KotlinHome) { throw 'Set -KotlinHome to the Kotlin compiler distribution directory.' }
$kotlinLib = Join-Path $KotlinHome 'lib'
foreach ($name in 'kotlin-compiler.jar','kotlin-stdlib.jar','kotlinx-coroutines-core-jvm.jar') {
    if (-not (Test-Path -LiteralPath (Join-Path $kotlinLib $name) -PathType Leaf)) {
        throw "Missing $name in $kotlinLib. Check -KotlinHome."
    }
}

if (-not $JsonJar) {
    $cache = Join-Path $env:USERPROFILE '.m2\repository\com\vaadin\external\google\android-json'
    $JsonJar = (Get-ChildItem -LiteralPath $cache -Filter '*.jar' -Recurse -File -ErrorAction SilentlyContinue |
        Where-Object Name -NotMatch '-(sources|javadoc|tests)\.jar$' |
        Sort-Object FullName -Descending | Select-Object -First 1).FullName
}
if (-not $JsonJar -or -not (Test-Path -LiteralPath $JsonJar -PathType Leaf)) {
    throw 'Provide -JsonJar with an executable org.json library, e.g. the android-json Maven artifact.'
}
$JsonJar = (Resolve-Path -LiteralPath $JsonJar).Path

$java = (Get-Command java -CommandType Application -ErrorAction Stop | Select-Object -First 1).Source
$sourceDir = Join-Path $repo 'app/src/main/kotlin/everlogue/trip'
$sources = @(Get-ChildItem -LiteralPath $sourceDir -Filter '*.kt' -File | ForEach-Object FullName)
$sources += @(Get-ChildItem -LiteralPath (Join-Path $repo 'app/src/main/kotlin/everlogue/contracts') -Filter '*.kt' -File | ForEach-Object FullName)
if ($sources.Count -eq 0) { throw "No Kotlin sources in $sourceDir" }
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'app/src/main/java/com/everlogue/app/recap/StoryCardContent.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/ArrivalAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/ContractAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/PersistenceAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/StoryAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/MediaAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/SceneV2Acceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/ContentAcceptance.kt')).Path
$sources += (Resolve-Path -LiteralPath (Join-Path $repo 'tools/acceptance/AiPreparationAcceptance.kt')).Path
$fixtures = (Resolve-Path -LiteralPath (Join-Path $repo 'west-lake-team-specs-v0.1.1/fixtures/west_lake')).Path
$legacyFixtures = Join-Path $fixtures 'v1'
$libs = @((Join-Path $kotlinLib 'kotlin-stdlib.jar'), (Join-Path $kotlinLib 'kotlinx-coroutines-core-jvm.jar'), $JsonJar) -join ';'
$jar = Join-Path ([IO.Path]::GetTempPath()) ("everlogue-arrival-{0}.jar" -f [guid]::NewGuid())

$previousEncoding = [Console]::OutputEncoding
try {
    [Console]::OutputEncoding = [Text.UTF8Encoding]::new($false)
    $encodingFlags = @('-Dfile.encoding=UTF-8', '-Dsun.stdout.encoding=UTF-8', '-Dsun.stderr.encoding=UTF-8')
    & $java @encodingFlags -cp "$kotlinLib/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -kotlin-home $KotlinHome -jvm-target 17 -classpath $libs -d $jar @sources
    if ($LASTEXITCODE -ne 0) { throw "Kotlin compilation failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.ArrivalAcceptanceKt $legacyFixtures
    if ($LASTEXITCODE -ne 0) { throw "Arrival acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.ContractAcceptanceKt $legacyFixtures
    if ($LASTEXITCODE -ne 0) { throw "Contract acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.PersistenceAcceptanceKt $legacyFixtures
    if ($LASTEXITCODE -ne 0) { throw "Persistence acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.StoryAcceptanceKt $legacyFixtures
    if ($LASTEXITCODE -ne 0) { throw "Story acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.MediaAcceptanceKt $legacyFixtures
    if ($LASTEXITCODE -ne 0) { throw "Media acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.SceneV2AcceptanceKt $fixtures
    if ($LASTEXITCODE -ne 0) { throw "Scene v2 acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.ContentAcceptanceKt (Split-Path -Parent $fixtures)
    if ($LASTEXITCODE -ne 0) { throw "Content acceptance failed (exit $LASTEXITCODE)." }
    & $java @encodingFlags -cp "$jar;$libs" everlogue.trip.AiPreparationAcceptanceKt $repo
    if ($LASTEXITCODE -ne 0) { throw "AI preparation acceptance failed (exit $LASTEXITCODE)." }
} finally {
    [Console]::OutputEncoding = $previousEncoding
    if (Test-Path -LiteralPath $jar -PathType Leaf) { Remove-Item -LiteralPath $jar }
}
