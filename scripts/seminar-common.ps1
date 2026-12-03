$seminarRepo = Split-Path -Parent $PSScriptRoot
$seminarDirectory = Join-Path $env:LOCALAPPDATA 'SpringLab/seminar'
$seminarState = Join-Path $seminarDirectory 'state.json'

function Lock-SeminarState {
    [void][IO.Directory]::CreateDirectory($seminarDirectory)
    try {
        return [IO.File]::Open((Join-Path $seminarDirectory 'lock'), 'OpenOrCreate', 'ReadWrite', 'None')
    } catch [IO.IOException] {
        throw 'Another SpringLab start or stop is in progress.'
    }
}

function Save-SeminarState($children, $runId) {
    $pending = "$seminarState.tmp"
    $snapshot = @{ version = 1; runId = $runId; children = @($children.ToArray()) }
    [IO.File]::WriteAllText($pending, ($snapshot | ConvertTo-Json -Depth 4))
    [IO.File]::Move($pending, $seminarState, $true)
}

function Stop-SeminarChildren($children) {
    # Disconnect external access before stopping the JVM.
    foreach ($child in @($children | Sort-Object -Property @{ Expression = { $_.kind -eq 'tunnel' }; Descending = $true })) {
        $process = Get-Process -Id $child.pid -ErrorAction SilentlyContinue
        if (-not $process) { continue }
        try {
            # Keep an open OS handle through identity validation and termination.
            $null = $process.Handle
            if ($process.HasExited) { continue }
            if ($process.StartTime.ToUniversalTime().Ticks -ne $child.startedUtcTicks -or
                $process.Path -ine $child.path) { continue }
            $process.Kill()
            if (-not $process.WaitForExit(10000)) {
                throw "SpringLab process $($child.pid) did not stop."
            }
        } catch [System.InvalidOperationException] {
            if (-not $process.HasExited) { throw }
        } finally {
            $process.Dispose()
        }
    }
}

function Get-SeminarPortGuard([int]$port) {
    $existing = [Net.NetworkInformation.IPGlobalProperties]::GetIPGlobalProperties().GetActiveTcpListeners()
    if ($existing.Port -contains $port) { throw "Port $port already has a TCP listener. No tunnel was started for that listener." }
    $listener = [Net.Sockets.TcpListener]::new([Net.IPAddress]::Loopback, $port)
    $listener.ExclusiveAddressUse = $true
    try {
        $listener.Start()
        return $listener
    } catch {
        $listener.Stop()
        throw "Could not reserve loopback port $port."
    }
}

function Assert-SeminarListener($process, [int]$port) {
    $listeners = @(Get-NetTCPConnection -State Listen -OwningProcess $process.Id -ErrorAction SilentlyContinue)
    if (-not ($listeners | Where-Object { $_.LocalPort -eq $port -and $_.LocalAddress -eq '127.0.0.1' }) -or
        ($listeners | Where-Object { $_.LocalAddress -notin '127.0.0.1', '::1' })) {
        throw 'The launched JVM does not own the expected loopback-only listener.'
    }
}
