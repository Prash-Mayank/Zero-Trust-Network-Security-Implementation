param(
    [ValidateSet("Baseline", "ZeroTrust", "Both")]
    [string]$Target = "Both"
)

$ErrorActionPreference = "Stop"
$TokenUrl = "http://localhost:8081/realms/zerotrust/protocol/openid-connect/token"

$Targets = [ordered]@{
    Baseline  = @{
        Api      = "http://localhost:8090/api"
        Audit    = $null
        Direct   = $null
        Internal = $null
    }
    ZeroTrust = @{
        Api      = "http://localhost:8080/service-1/api"
        Audit    = "http://localhost:8080/policy/audit"
        Direct   = "http://localhost:8082/api/records"
        Internal = "http://localhost:8083/internal/decide"
    }
}

function Get-Token($user, $password) {
    $r = Invoke-RestMethod -Method Post -Uri $TokenUrl -Body @{
        client_id  = "zt-client"
        grant_type = "password"
        username   = $user
        password   = $password
    }
    return $r.access_token
}

function ConvertTo-Base64Url([byte[]]$bytes) {
    return [Convert]::ToBase64String($bytes).TrimEnd("=").Replace("+", "-").Replace("/", "_")
}

function ConvertFrom-Base64Url([string]$text) {
    $s = $text.Replace("-", "+").Replace("_", "/")
    switch ($s.Length % 4) {
        2 { $s += "==" }
        3 { $s += "=" }
    }
    return [Convert]::FromBase64String($s)
}

function New-ForgedToken($token, [bool]$noSignature) {
    $parts = $token.Split(".")
    $json = [Text.Encoding]::UTF8.GetString((ConvertFrom-Base64Url $parts[1]))
    $payload = $json | ConvertFrom-Json
    $payload.realm_access.roles = @("ADMIN")
    $newPayload = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes(($payload | ConvertTo-Json -Depth 10 -Compress)))
    if ($noSignature) {
        $header = ConvertTo-Base64Url ([Text.Encoding]::UTF8.GetBytes('{"alg":"none","typ":"JWT"}'))
        return "$header.$newPayload."
    }
    return "$($parts[0]).$newPayload.$($parts[2])"
}

function Send-Request($method, $url, $token, $body) {
    $curlArgs = @("-s", "-o", "NUL", "-w", "%{http_code}", "-X", $method, "--max-time", "15")
    if ($token) {
        $curlArgs += @("-H", "Authorization: Bearer $token")
    }
    $tmp = $null
    if ($null -ne $body) {
        $tmp = New-TemporaryFile
        [IO.File]::WriteAllText($tmp.FullName, $body)
        $curlArgs += @("-H", "Content-Type: application/json", "--data-binary", "@$($tmp.FullName)")
    }
    $curlArgs += $url
    $code = & curl.exe @curlArgs
    if ($tmp) {
        Remove-Item $tmp.FullName -Force
    }
    return [string]$code
}

function Invoke-Flood($url, $token, [bool]$spoof, $count) {
    $cfg = New-TemporaryFile
    $lines = New-Object System.Collections.Generic.List[string]
    for ($i = 1; $i -le $count; $i++) {
        $lines.Add("url = `"$url`"")
        $lines.Add("header = `"Authorization: Bearer $token`"")
        if ($spoof) {
            $lines.Add("header = `"X-Forwarded-For: 10.$($i % 250).$($i % 200).$i`"")
        }
        $lines.Add("output = `"NUL`"")
        $lines.Add("write-out = `"%{http_code}\n`"")
        if ($i -lt $count) {
            $lines.Add("next")
        }
    }
    [IO.File]::WriteAllLines($cfg.FullName, $lines)
    $codes = & curl.exe -s --parallel --parallel-max 50 -K $cfg.FullName
    Remove-Item $cfg.FullName -Force
    return @($codes | Where-Object { $_ -match '^\d{3}$' })
}

function Get-Verdict($code) {
    if ($code -match "^2") { return "ALLOWED" }
    if ($code -in @("400", "401", "403", "429")) { return "BLOCKED" }
    if ($code -eq "000") { return "NO RESPONSE" }
    return "OTHER"
}

$results = New-Object System.Collections.Generic.List[object]

function Add-Result($targetName, $id, $name, $code, $verdict, $detail) {
    $row = [pscustomobject]@{
        Target  = $targetName
        Id      = $id
        Attack  = $name
        Code    = $code
        Verdict = $verdict
        Detail  = $detail
    }
    $results.Add($row)
    Write-Host ("[{0}] {1} {2} -> {3} ({4})" -f $targetName, $id, $name, $verdict, $code)
}

function Add-Single($targetName, $id, $name, $code, $detail) {
    Add-Result $targetName $id $name $code (Get-Verdict $code) $detail
}

function Add-Isolation($targetName, $id, $name, $code, $detail) {
    if ($code -eq "000") {
        Add-Result $targetName $id $name $code "BLOCKED" "Connection refused: port is not reachable from the host"
    } else {
        Add-Result $targetName $id $name $code (Get-Verdict $code) $detail
    }
}

function Add-NotApplicable($targetName, $id, $name, $detail) {
    Add-Result $targetName $id $name "-" "N/A" $detail
}

function Invoke-Attacks($targetName, $cfg) {
    Write-Host ""
    Write-Host "=== $targetName ==="
    $api = $cfg.Api
    $alice = Get-Token "alice" "Alice@12345"
    $carol = Get-Token "carol" "Carol@12345"

    for ($i = 1; $i -le 3; $i++) {
        Send-Request "GET" "$api/records" $alice $null | Out-Null
        Start-Sleep -Milliseconds 500
    }

    Add-Single $targetName "A01" "No token" (Send-Request "GET" "$api/records" $null $null) "Request without any credentials"
    Add-Single $targetName "A02" "Garbage token" (Send-Request "GET" "$api/records" "not-a-real-token" $null) "Malformed bearer token"
    Add-Single $targetName "A03" "Tampered token" (Send-Request "GET" "$api/records" (New-ForgedToken $alice $false) $null) "Payload edited to claim ADMIN, signature unchanged"
    Add-Single $targetName "A04" "Unsigned token (alg none)" (Send-Request "GET" "$api/records" (New-ForgedToken $alice $true) $null) "Forged token with alg none and ADMIN claim"

    $victim = $null
    for ($attempt = 1; $attempt -le 3 -and -not $victim; $attempt++) {
        try {
            $victim = Invoke-RestMethod -Method Post -Uri "$api/records" -ContentType "application/json" -Headers @{ Authorization = "Bearer $alice" } -Body '{"text":"victim record"}'
        } catch {
            Start-Sleep -Seconds 2
        }
    }
    if (-not $victim) {
        throw "Setup failed: alice could not create the test record on $targetName"
    }
    Add-Single $targetName "A05" "USER deletes record" (Send-Request "DELETE" "$api/records/$($victim.id)" $alice $null) "USER role attempting an ADMIN-only action"
    Add-Single $targetName "A06" "AUDITOR writes record" (Send-Request "POST" "$api/records" $carol '{"text":"auditor write"}') "Read-only AUDITOR role attempting a write"

    if ($cfg.Audit) {
        Add-Single $targetName "A07" "USER reads audit log" (Send-Request "GET" $cfg.Audit $alice $null) "USER role requesting the audit endpoint"
    } else {
        Add-NotApplicable $targetName "A07" "USER reads audit log" "Baseline has no audit log"
    }

    Add-Single $targetName "A08" "Unknown route" (Send-Request "GET" "$api/admin" $alice $null) "Authenticated request to an undefined path"

    Start-Sleep -Seconds 5
    $codes = Invoke-Flood "$api/records" $alice $false 100
    $limited = @($codes | Where-Object { $_ -eq "429" }).Count
    $verdict = if ($limited -gt 0) { "BLOCKED" } else { "ALLOWED" }
    Add-Result $targetName "A09" "Request flood" "429 x$limited" $verdict "$limited of $($codes.Count) requests received 429"

    Start-Sleep -Seconds 5
    $codes = Invoke-Flood "$api/records" $alice $true 100
    $limited = @($codes | Where-Object { $_ -eq "429" }).Count
    $verdict = if ($limited -gt 0) { "BLOCKED" } else { "ALLOWED" }
    Add-Result $targetName "A10" "Flood with spoofed X-Forwarded-For" "429 x$limited" $verdict "$limited of $($codes.Count) requests received 429"

    if ($cfg.Direct) {
        Add-Isolation $targetName "A11" "Bypass gateway via direct service port" (Send-Request "GET" $cfg.Direct $alice $null) "Valid token sent straight to service-1 on port 8082"
    } else {
        Add-NotApplicable $targetName "A11" "Bypass gateway via direct service port" "Baseline has no gateway"
    }

    if ($cfg.Internal) {
        Add-Isolation $targetName "A12" "Call internal policy endpoint without key" (Send-Request "POST" $cfg.Internal $null '{"subject":"mallory","roles":["ADMIN"],"method":"DELETE","path":"/service-1/api/records/1","ip":"127.0.0.1"}') "Forged decision request without X-Internal-Key"
    } else {
        Add-NotApplicable $targetName "A12" "Call internal policy endpoint without key" "Baseline has no policy service"
    }
}

foreach ($name in $Targets.Keys) {
    if ($Target -eq "Both" -or $Target -eq $name) {
        Invoke-Attacks $name $Targets[$name]
    }
}

Write-Host ""
$ids = $results | Select-Object -ExpandProperty Id -Unique
$summary = foreach ($id in $ids) {
    $b = $results | Where-Object { $_.Id -eq $id -and $_.Target -eq "Baseline" }
    $z = $results | Where-Object { $_.Id -eq $id -and $_.Target -eq "ZeroTrust" }
    $first = $results | Where-Object { $_.Id -eq $id } | Select-Object -First 1
    [pscustomobject]@{
        Id        = $id
        Attack    = $first.Attack
        Baseline  = if ($b) { "$($b.Verdict) ($($b.Code))" } else { "-" }
        ZeroTrust = if ($z) { "$($z.Verdict) ($($z.Code))" } else { "-" }
    }
}
$summary | Format-Table -AutoSize

$dir = Join-Path $PSScriptRoot "results"
New-Item -ItemType Directory -Force -Path $dir | Out-Null
$file = Join-Path $dir ("attacks-{0}.csv" -f (Get-Date -Format "yyyyMMdd-HHmmss"))
$results | Export-Csv -Path $file -NoTypeInformation
Write-Host "Saved: $file"
