#Requires -Version 7.4
[CmdletBinding()]
param(
    [Parameter(Mandatory)][ValidateSet('Local', 'Quick', 'Named')][string]$Mode,
    [string]$JavaHome = $env:JAVA_HOME,
    [string]$CloudflaredPath,
    [string]$NamedOrigin,
    [guid]$TunnelId,
    [string]$CredentialsFile,
    [switch]$AllowPublicQuickTunnel,
    [switch]$NoParticipationCode,
    [ValidateRange(1024, 65535)][int]$Port = 8080,
    [ValidateRange(64, 1024)][int]$InitialHeapMiB = 128,
    [ValidateRange(128, 2048)][int]$MaxHeapMiB = 384,
    [ValidateRange(1, 1000)][int]$MaxSandboxes = 15,
    [ValidateRange(1, 64)][int]$MaxConcurrent = 2,
    [ValidateRange(1, 100000)][int]$RequestsPerMinute = 300,
    [ValidateRange(1, 10000)][int]$SessionRequestsPerMinute = 60,
    [ValidateRange(1, 86400)][int]$IdleSeconds = 1800,
    [ValidateRange(1, 86400)][int]$LifetimeSeconds = 14400,
    [ValidateRange(1, 65536)][int]$MaxBodyBytes = 16384,
    [ValidateRange(5, 180)][int]$StartupTimeoutSeconds = 60
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'seminar-common.ps1')

function Get-BundledJar {
    $path = Join-Path $seminarRepo 'backend/target/springlab-0.1.0.jar'
    if (-not (Test-Path -LiteralPath $path -PathType Leaf)) {
        throw 'Build the bundled SpringLab JAR first. See docs/11-cloudflare-tunnel-deployment.md.'
    }
    $zip = [IO.Compression.ZipFile]::OpenRead($path)
    try {
        foreach ($entry in @('BOOT-INF/classes/springlab-ui/index.html',
                'BOOT-INF/classes/com/springlab/labs/transaction/SeminarSettings.class')) {
            if ($null -eq $zip.GetEntry($entry)) { throw 'The JAR lacks the seminar configuration or packaged UI.' }
        }
    } finally { $zip.Dispose() }
    return $path
}

function Start-SeminarChild($kind, $binary, $arguments, $settings) {
    $child = Start-Process -FilePath $binary -ArgumentList $arguments -WorkingDirectory $seminarDirectory @processOptions @settings
    try {
        $null = $child.Handle
        $children.Add(@{
            kind = $kind
            pid = $child.Id
            startedUtcTicks = $child.StartTime.ToUniversalTime().Ticks
            # The child path metadata may be unavailable immediately after launch.
            path = $binary
        })
        Save-SeminarState $children $runId
    } catch {
        if (-not $child.HasExited) {
            $child.Kill()
            [void]$child.WaitForExit(10000)
        }
        throw
    }
    return $child
}

function Read-SeminarEndpoint([string]$origin, [string]$path, [hashtable]$headers = @{}) {
    $handler = [Net.Http.HttpClientHandler]::new()
    $handler.AllowAutoRedirect = $false
    $handler.UseCookies = $false
    $handler.UseProxy = -not $origin.StartsWith('http://127.0.0.1:')
    $client = [Net.Http.HttpClient]::new($handler)
    $client.Timeout = [TimeSpan]::FromSeconds(5)
    $request = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::Get, "$origin$path")
    try {
        foreach ($key in $headers.Keys) { $request.Headers.Add($key, $headers[$key]) }
        $response = $client.Send($request)
        try {
            return @{
                status = [int]$response.StatusCode
                location = $response.Headers.Location
                body = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
                cache = [string]$response.Headers.CacheControl
                edgeCache = if ($response.Headers.Contains('CF-Cache-Status')) {
                    $response.Headers.GetValues('CF-Cache-Status') -join ','
                } else { '' }
            }
        } finally { $response.Dispose() }
    } catch [Net.Http.HttpRequestException] { Write-Verbose "Request $path transport error: $($_.Exception.InnerException.SocketErrorCode)"; return $null
    } catch [OperationCanceledException] { Write-Verbose "Request $path timed out."; return $null
    } finally {
        $request.Dispose()
        $client.Dispose()
    }
}

function Assert-PrivateEdge($origin) {
    foreach ($route in '/', '/actuator/health', '/api/v1/session') {
        $reply = Read-SeminarEndpoint $origin $route
        if ($reply.status -notin 302, 303, 307 -or -not $reply.location.IsAbsoluteUri -or
            $reply.location.Scheme -ne 'https' -or $reply.location.DnsSafeHost -notlike '*.cloudflareaccess.com' -or
            -not $reply.location.AbsolutePath.StartsWith('/cdn-cgi/access/login')) {
            throw "Cloudflare Access did not challenge an unauthenticated request to $route."
        }
    }
}

function Wait-SeminarReady($origin, $process, [hashtable]$headers = @{}) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    do {
        if ($process.HasExited -or ($jvm -and $jvm.HasExited)) { throw "A SpringLab child exited before $originLabel readiness. See the local logs." }
        $health = Read-SeminarEndpoint $origin '/actuator/health' $headers
        if ($health.status -eq 200 -and $health.body -match '^\s*\{\s*"status"\s*:\s*"UP"\s*\}\s*$') {
            $session = Read-SeminarEndpoint $origin '/api/v1/session' $headers
            $page = Read-SeminarEndpoint $origin '/' $headers
            if ($session.status -eq 200 -and $session.body -match '"mode"\s*:\s*"seminar"' -and
                $session.cache -match '\bno-store\b' -and $session.edgeCache -notmatch 'HIT|STALE|REVALIDATED|UPDATING|EXPIRED' -and
                $page.status -eq 200 -and $page.body -match '<div id="root"') { return }
        }
        Start-Sleep -Milliseconds 250
    } while ($timer.Elapsed.TotalSeconds -lt $StartupTimeoutSeconds)
    throw "$originLabel readiness timed out. Check the local logs, Cloudflare route, access and caching configuration."
}

if (-not $IsWindows) { throw 'Use PowerShell 7.4 or later on Windows.' }
if ($InitialHeapMiB -gt $MaxHeapMiB -or $IdleSeconds -gt $LifetimeSeconds) {
    throw 'The initial heap must fit within the maximum heap and the idle timeout within the lifetime.'
}
$jar = Get-BundledJar
if (-not $JavaHome) { throw 'Set JAVA_HOME or pass -JavaHome with a patched Java 21 installation.' }
$java = (Get-Item -LiteralPath (Join-Path $JavaHome 'bin/java.exe')).FullName
# Avoid evaluating settings normally inherited by the JVM, including during the version probe.
$cleanEnvironment = @{}
Get-ChildItem Env: | Where-Object Name -Match '^(JAVA_TOOL_OPTIONS$|_JAVA_OPTIONS$|JDK_JAVA_OPTIONS$|SPRING_|SPRINGLAB[_.]|SERVER_|MANAGEMENT_|LOGGING_|TUNNEL_|CF_|CLOUDFLARE_)' |
    ForEach-Object { $cleanEnvironment[$_.Name] = $null }
$versionProbe = [Diagnostics.ProcessStartInfo]::new($java, '-version')
$versionProbe.UseShellExecute = $false
$versionProbe.CreateNoWindow = $true
$versionProbe.RedirectStandardError = $true
foreach ($key in $cleanEnvironment.Keys) { [void]$versionProbe.Environment.Remove($key) }
$probe = [Diagnostics.Process]::Start($versionProbe)
try {
    $javaVersion = $probe.StandardError.ReadToEnd()
    $probe.WaitForExit()
    if ($probe.ExitCode -ne 0 -or $javaVersion -notmatch 'version "(21\.\d+\.\d+(?:\.\d+)?)(?:\+[^"]+)?"' -or
        [version]$Matches[1] -lt [version]'21.0.13.1') {
        throw 'Use Java 21.0.13.1 or a newer patched Java 21 release.'
    }
} finally { $probe.Dispose() }

$edgeHeaders = @{}
if ($Mode -ne 'Local') {
    $connector = if ($CloudflaredPath) { (Get-Item -LiteralPath $CloudflaredPath).FullName }
        else { (Get-Command cloudflared.exe -CommandType Application -ErrorAction SilentlyContinue).Source }
    if (-not $connector -or [IO.Path]::GetExtension($connector) -ine '.exe') {
        throw 'cloudflared.exe was not found. Install it or pass -CloudflaredPath. See docs/11-cloudflare-tunnel-deployment.md.'
    }
    $connectorVersion = & $connector --version 2>$null
    if ($LASTEXITCODE -ne 0 -or ($connectorVersion -join ' ') -notmatch 'cloudflared version') {
        throw 'The selected executable did not report a cloudflared version.'
    }
    if ($Mode -eq 'Quick' -and -not $AllowPublicQuickTunnel) {
        throw 'Quick Tunnel is public. Use Named for a private rehearsal or explicitly select -AllowPublicQuickTunnel.'
    }
    if ($Mode -eq 'Named') {
        if ($NamedOrigin -cnotmatch '^https://(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}$' -or
            $NamedOrigin -like '*.trycloudflare.com' -or -not $TunnelId -or $TunnelId -eq [guid]::Empty -or -not $CredentialsFile) {
            throw 'Named mode requires the exact lowercase HTTPS hostname, tunnel UUID, and local tunnel credentials file.'
        }
        $credentialPath = (Get-Item -LiteralPath $CredentialsFile).FullName
        if ($credentialPath.StartsWith("$seminarRepo\", [StringComparison]::OrdinalIgnoreCase)) {
            throw 'Keep Cloudflare credentials outside the repository.'
        }
        try {
            $credentials = Get-Content -Raw -LiteralPath $credentialPath | ConvertFrom-Json
            if ([guid]$credentials.TunnelID -ne $TunnelId -or -not $credentials.TunnelSecret) { throw 'Unexpected credential format.' }
        } catch { throw 'The credentials file does not match the named tunnel UUID.' }
        finally { $credentials = $null }
        $edgeHeaders['CF-Access-Client-Id'] = $env:SPRINGLAB_CF_ACCESS_CLIENT_ID
        $edgeHeaders['CF-Access-Client-Secret'] = $env:SPRINGLAB_CF_ACCESS_CLIENT_SECRET
        if (-not $edgeHeaders['CF-Access-Client-Id'] -or -not $edgeHeaders['CF-Access-Client-Secret']) {
            throw 'Named mode requires process-local Cloudflare Access service token variables.'
        }
    }
}
$guard = $null
$lock = Lock-SeminarState
$children = [Collections.Generic.List[hashtable]]::new()
$runId = [guid]::NewGuid().ToString()
$success = $false
$processOptions = @{ PassThru = $true; WindowStyle = 'Hidden' }
$config = Join-Path $seminarDirectory 'connector.json'
$connectorOut = Join-Path $seminarDirectory 'cloudflared.stdout.log'
$connectorErr = Join-Path $seminarDirectory 'cloudflared.stderr.log'
try {
    if (Test-Path -LiteralPath $seminarState) {
        throw 'A SpringLab session record already exists. Use stop-seminar.ps1 before starting again.'
    }
    $guard = Get-SeminarPortGuard $Port
    if ($Mode -ne 'Local') {
        if ($Mode -eq 'Quick' -and $NoParticipationCode) {
            Write-Warning 'Public Quick Tunnel without a participation code: anyone with the URL can start an anonymous session. Use Named mode with Cloudflare Access for a private rehearsal.'
        }
        $confirmation = if ($Mode -eq 'Quick') { 'PUBLIC QUICK TUNNEL' } else { 'PRIVATE NAMED TUNNEL' }
        if ((Read-Host "Type $confirmation to authorize this external connection") -cne $confirmation) {
            throw 'Owner confirmation was not given.'
        }
    }
    $code = $null
    if (-not $NoParticipationCode) {
        $code = $env:SPRINGLAB_SEMINAR_PARTICIPATION_CODE
        if (-not $code) {
            $inputSecret = Read-Host 'Seminar participation code (8-128 printable ASCII characters, no spaces)' -AsSecureString
            $pointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($inputSecret)
            try { $code = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($pointer) }
            finally {
                [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($pointer)
                $inputSecret.Dispose()
            }
        }
        if ($code -cnotmatch '\A[!-~]{8,128}\z') { throw 'The seminar participation code does not meet the required format.' }
    }
    $local = "http://127.0.0.1:$Port"
    $origin = $local
    $connectorLaunch = @{
        Environment = $cleanEnvironment
        RedirectStandardOutput = $connectorOut
        RedirectStandardError = $connectorErr
    }
    $connectorArgs = @('tunnel', '--config', ('"{0}"' -f $config), '--no-autoupdate',
        '--metrics', '127.0.0.1:0', '--protocol', 'http2')
    if ($Mode -eq 'Quick') {
        # Hold the reserved socket while cloudflared negotiates a generated hostname.
        [IO.File]::WriteAllText($config, '{}')
        $tunnel = Start-SeminarChild 'tunnel' $connector ($connectorArgs + @('--url', $local)) $connectorLaunch
        $timer = [Diagnostics.Stopwatch]::StartNew()
        $origin = $null
        do {
            if ($tunnel.HasExited) { throw 'cloudflared exited before announcing a Quick Tunnel hostname. See the local connector log.' }
            $line = Select-String -LiteralPath $connectorOut, $connectorErr -CaseSensitive -Pattern 'https://[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.trycloudflare\.com(?![a-z0-9.-])' |
                Select-Object -First 1
            if ($line) { $origin = $line.Matches[0].Value; break }
            Start-Sleep -Milliseconds 250
        } while ($timer.Elapsed.TotalSeconds -lt $StartupTimeoutSeconds)
        if (-not $origin) { throw 'cloudflared did not announce a valid Quick Tunnel hostname in time.' }
    } elseif ($Mode -eq 'Named') {
        $origin = $NamedOrigin
        Assert-PrivateEdge $origin
        $routing = @{
            tunnel = $TunnelId.ToString()
            'credentials-file' = $credentialPath
            ingress = @(@{ hostname = ([uri]$origin).DnsSafeHost; service = $local }, @{ service = 'http_status:404' })
        }
        [IO.File]::WriteAllText($config, ($routing | ConvertTo-Json -Depth 5))
    }

    $javaEnvironment = $cleanEnvironment.Clone()
    $javaSettings = @{
        SPRING_PROFILES_ACTIVE = 'seminar,bundled'
        SPRING_CONFIG_LOCATION = 'classpath:/'
        SERVER_ADDRESS = '127.0.0.1'
        SERVER_PORT = "$Port"
        SERVER_FORWARD_HEADERS_STRATEGY = 'none'
        SPRINGLAB_SEMINAR_ORIGIN = $origin
        SPRINGLAB_SEMINAR_LOCAL_HTTP = if ($Mode -eq 'Local') { 'true' } else { $null }
        SPRINGLAB_SEMINAR_PARTICIPATION_CODE = $code
        SPRINGLAB_SEMINAR_MAX_SANDBOXES = "$MaxSandboxes"
        SPRINGLAB_SEMINAR_MAX_CONCURRENT = "$MaxConcurrent"
        SPRINGLAB_SEMINAR_REQUESTS_PER_MINUTE = "$RequestsPerMinute"
        SPRINGLAB_SEMINAR_SESSION_REQUESTS_PER_MINUTE = "$SessionRequestsPerMinute"
        SPRINGLAB_SEMINAR_IDLE_SECONDS = "$IdleSeconds"
        SPRINGLAB_SEMINAR_LIFETIME_SECONDS = "$LifetimeSeconds"
        SPRINGLAB_SEMINAR_MAX_BODY_BYTES = "$MaxBodyBytes"
    }
    foreach ($key in $javaSettings.Keys) { $javaEnvironment[$key] = $javaSettings[$key] }
    $javaLaunch = @{
        Environment = $javaEnvironment
        RedirectStandardOutput = (Join-Path $seminarDirectory 'java.stdout.log')
        RedirectStandardError = (Join-Path $seminarDirectory 'java.stderr.log')
    }
    $guard.Stop()
    $guard = $null
    $jvm = Start-SeminarChild 'java' $java @("-Xms$($InitialHeapMiB)m", "-Xmx$($MaxHeapMiB)m", '-jar', ('"{0}"' -f $jar)) $javaLaunch
    $originLabel = 'loopback'
    Wait-SeminarReady $local $jvm
    Assert-SeminarListener $jvm $Port
    if ($Mode -eq 'Named') {
        $tunnel = Start-SeminarChild 'tunnel' $connector ($connectorArgs + @('run', $TunnelId.ToString())) $connectorLaunch
    }
    if ($Mode -ne 'Local') {
        $originLabel = 'external'
        Wait-SeminarReady $origin $tunnel $edgeHeaders
        if ($Mode -eq 'Named') { Assert-PrivateEdge $origin }
        Assert-SeminarListener $jvm $Port
        if ($tunnel.HasExited) { throw 'The connector stopped during the readiness checks.' }
    }
    $success = $true
    Write-Output "SpringLab is ready ($Mode): $origin"
} finally {
    try {
        if ($guard) { $guard.Stop() }
        if (-not $success) {
            Stop-SeminarChildren $children
            if ($children.Count -gt 0) {
                [IO.File]::Delete($seminarState)
                [IO.File]::Delete("$seminarState.tmp")
            }
            if (-not (Test-Path -LiteralPath $seminarState)) { [IO.File]::Delete($config) }
        }
    } finally {
        $edgeHeaders.Clear()
        if ($javaEnvironment) { $javaEnvironment.Clear() }
        if ($javaSettings) { $javaSettings.Clear() }
        $code = $null
        $lock.Dispose()
    }
}

if ($Mode -ne 'Local') {
    # Keep the connector supervised after readiness, including if the JVM exits unexpectedly.
    try {
        while (-not $jvm.HasExited -and -not $tunnel.HasExited) {
            Start-Sleep -Milliseconds 250
        }
        Write-Output 'A managed process exited. Disconnecting SpringLab. Check the local logs if unexpected.'
    } finally {
        Stop-SeminarChildren $children
        try { $cleanupLock = Lock-SeminarState } catch [System.Management.Automation.RuntimeException] { $cleanupLock = $null }
        if ($cleanupLock) {
            try {
                if ((Test-Path -LiteralPath $seminarState) -and
                    (Get-Content -Raw -LiteralPath $seminarState | ConvertFrom-Json).runId -eq $runId) {
                    [IO.File]::Delete($config)
                    [IO.File]::Delete($seminarState)
                }
            } finally { $cleanupLock.Dispose() }
        }
    }
}
