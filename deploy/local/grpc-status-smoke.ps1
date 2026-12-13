param([long]$NotificationId = 63)
$ErrorActionPreference = 'Stop'
$repo = [IO.Path]::GetFullPath((Join-Path $PSScriptRoot '../..'))
$probeDir = Join-Path $repo 'target/grpc-smoke'
$classpathFile = Join-Path $repo 'target/grpc-smoke-classpath.txt'
if (-not (Test-Path (Join-Path $repo 'target/classes'))) { throw 'Run mvnw.cmd -DskipTests compile first with Java 21 or later.' }
New-Item -ItemType Directory -Path $probeDir -Force | Out-Null
Push-Location $repo
try {
    if (-not (Test-Path $classpathFile)) {
        & ./mvnw.cmd -B -q dependency:build-classpath "-Dmdep.outputFile=$classpathFile"
        if ($LASTEXITCODE -ne 0) { throw 'Could not resolve the existing gRPC classpath' }
    }
    $dependencies = [IO.File]::ReadAllText($classpathFile).Trim()
    $compiler = if ($env:JAVA_HOME) { Join-Path $env:JAVA_HOME 'bin/javac.exe' } else { 'javac.exe' }
    & $compiler --release 21 -cp "$repo/target/classes;$dependencies" -d $probeDir (Join-Path $PSScriptRoot 'GrpcStatusSmoke.java')
    if ($LASTEXITCODE -ne 0) { throw 'Could not compile the live gRPC probe' }
    $mavenRepo = Join-Path $env:USERPROFILE '.m2/repository'
    $linuxDependencies = ($dependencies.Split(';') | ForEach-Object {
        $full = [IO.Path]::GetFullPath($_)
        $prefix = [IO.Path]::GetFullPath($mavenRepo).TrimEnd('\') + '\'
        if (-not $full.StartsWith($prefix,[StringComparison]::OrdinalIgnoreCase)) { throw 'Classpath dependency is outside the mounted Maven repository' }
        '/m2/' + $full.Substring($prefix.Length).Replace('\','/')
    }) -join ':'
    $container = (& docker compose -f (Join-Path $PSScriptRoot 'compose.yml') ps -q notification-service).Trim()
    if (-not $container) { throw 'Start Notification Service first' }
    $previousToken = $env:NOTIFICATION_GRPC_AUTH_TOKEN
    try {
        $line = [IO.File]::ReadAllLines((Join-Path $PSScriptRoot '.env')) | Where-Object { $_.StartsWith('NOTIFICATION_GRPC_AUTH_TOKEN=') }
        if (-not $line) { throw 'Run init-env.ps1 first' }
        $env:NOTIFICATION_GRPC_AUTH_TOKEN = $line.Substring('NOTIFICATION_GRPC_AUTH_TOKEN='.Length)
        & docker run --rm --network "container:$container" --env NOTIFICATION_GRPC_AUTH_TOKEN --mount "type=bind,src=$probeDir,dst=/probe,readonly" --mount "type=bind,src=$repo/target/classes,dst=/app-classes,readonly" --mount "type=bind,src=$mavenRepo,dst=/m2,readonly" --entrypoint java eclipse-temurin:21-jre-alpine -cp "/probe:/app-classes:$linuxDependencies" GrpcStatusSmoke $NotificationId
        if ($LASTEXITCODE -ne 0) { throw 'Live gRPC status verification failed' }
    } finally { $env:NOTIFICATION_GRPC_AUTH_TOKEN = $previousToken }
} finally { Pop-Location }
