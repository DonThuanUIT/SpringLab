#Requires -Version 7.4
[CmdletBinding()]
param()

$ErrorActionPreference = 'Stop'
if (-not $IsWindows) { throw 'Use PowerShell 7.4 or later on Windows.' }
. (Join-Path $PSScriptRoot 'seminar-common.ps1')

$lock = Lock-SeminarState
try {
    if (-not (Test-Path -LiteralPath $seminarState)) {
        Write-Output 'No launcher-managed SpringLab processes are recorded.'
        return
    }
    try {
        $record = Get-Content -Raw -LiteralPath $seminarState | ConvertFrom-Json
        $children = @($record.children)
        if ($record.version -ne 1 -or $children.Count -gt 2 -or
            ($children | Where-Object { $_.kind -notin 'java', 'tunnel' -or $_.pid -lt 1 -or
                $_.startedUtcTicks -lt 1 -or -not [IO.Path]::IsPathFullyQualified($_.path) })) {
            throw 'Invalid process record.'
        }
    } catch { throw 'The SpringLab process record is invalid. No processes were stopped.' }
    Stop-SeminarChildren $children
    [IO.File]::Delete((Join-Path $seminarDirectory 'connector.json'))
    [IO.File]::Delete($seminarState)
    Write-Output 'Stopped the matching launcher-managed SpringLab processes. Stale entries were ignored.'
} finally { $lock.Dispose() }
