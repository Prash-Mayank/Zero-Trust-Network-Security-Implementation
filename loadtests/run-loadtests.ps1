param(
    [int]$Runs = 5,
    [int]$StartRun = 1
)

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$results = Join-Path $PSScriptRoot "results"

if (-not (Get-Command k6 -ErrorAction SilentlyContinue)) {
    throw "k6 is not installed. Install it with: winget install k6 --source winget"
}

New-Item -ItemType Directory -Force -Path $results | Out-Null
if ($StartRun -eq 1) {
    Get-ChildItem $results -Filter "*-run*.json" | Remove-Item -Force
}

function Get-Stats($values) {
    $list = @($values | ForEach-Object { [double]$_ })
    $mean = ($list | Measure-Object -Average).Average
    $sd = 0.0
    if ($list.Count -gt 1) {
        $squares = ($list | ForEach-Object { ($_ - $mean) * ($_ - $mean) } | Measure-Object -Sum).Sum
        $sd = [math]::Sqrt($squares / ($list.Count - 1))
    }
    return [pscustomobject]@{ Mean = $mean; Sd = $sd }
}

Push-Location $root
try {
    for ($run = $StartRun; $run -le $Runs; $run++) {
        $order = if ($run % 2 -eq 1) { @("baseline", "zerotrust") } else { @("zerotrust", "baseline") }
        foreach ($test in @("latency", "load")) {
            foreach ($target in $order) {
                Write-Host "Run $run of $Runs : $test : $target"
                & k6 run --quiet "loadtests/records.js" -e "TARGET=$target" -e "TEST=$test" -e "RUN=$run"
                if ($LASTEXITCODE -ne 0) {
                    throw "k6 failed for $target $test run $run"
                }
                Start-Sleep -Seconds 10
            }
        }
    }
}
finally {
    Pop-Location
}

$rows = @(Get-ChildItem $results -Filter "*-run*.json" | ForEach-Object { Get-Content $_.FullName -Raw | ConvertFrom-Json })
$stamp = Get-Date -Format "yyyyMMdd-HHmmss"
$rows | Sort-Object test, target, run | Export-Csv -Path (Join-Path $results "runs-$stamp.csv") -NoTypeInformation

$summary = foreach ($test in @("latency", "load")) {
    foreach ($target in @("baseline", "zerotrust")) {
        $set = @($rows | Where-Object { $_.test -eq $test -and $_.target -eq $target })
        if ($set.Count -eq 0) {
            continue
        }
        $avg = Get-Stats ($set | ForEach-Object { $_.avg_ms })
        $p95 = Get-Stats ($set | ForEach-Object { $_.p95_ms })
        $p99 = Get-Stats ($set | ForEach-Object { $_.p99_ms })
        $failed = Get-Stats ($set | ForEach-Object { $_.failed_rate * 100 })
        $rps = $null
        $rpsSd = $null
        if ($test -eq "load") {
            $r = Get-Stats ($set | ForEach-Object { $_.rps })
            $rps = [math]::Round($r.Mean, 1)
            $rpsSd = [math]::Round($r.Sd, 1)
        }
        [pscustomobject]@{
            Test       = $test
            Target     = $target
            Runs       = $set.Count
            AvgMs      = [math]::Round($avg.Mean, 2)
            AvgMsSd    = [math]::Round($avg.Sd, 2)
            P95Ms      = [math]::Round($p95.Mean, 2)
            P95MsSd    = [math]::Round($p95.Sd, 2)
            P99Ms      = [math]::Round($p99.Mean, 2)
            Rps        = $rps
            RpsSd      = $rpsSd
            FailedPct  = [math]::Round($failed.Mean, 2)
        }
    }
}

$summary | Export-Csv -Path (Join-Path $results "summary-$stamp.csv") -NoTypeInformation
Write-Host ""
$summary | Format-Table -AutoSize

foreach ($test in @("latency", "load")) {
    $b = $summary | Where-Object { $_.Test -eq $test -and $_.Target -eq "baseline" }
    $z = $summary | Where-Object { $_.Test -eq $test -and $_.Target -eq "zerotrust" }
    if ($b -and $z -and $b.AvgMs -gt 0 -and $b.P95Ms -gt 0) {
        $avgOver = [math]::Round((($z.AvgMs - $b.AvgMs) / $b.AvgMs) * 100, 1)
        $p95Over = [math]::Round((($z.P95Ms - $b.P95Ms) / $b.P95Ms) * 100, 1)
        Write-Host ("{0}: Zero Trust vs baseline, average latency {1}%, p95 latency {2}%" -f $test, $avgOver, $p95Over)
    }
}

Write-Host "Saved: $results"
