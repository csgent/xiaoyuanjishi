param(
    [string]$BaseUrl = "http://127.0.0.1:8080/loop",
    [string]$Account = "student01",
    [string]$Password = "123456",
    [int]$Runs = 5,
    [string]$OutputPath = ""
)

$ErrorActionPreference = "Stop"
$webSession = New-Object Microsoft.PowerShell.Commands.WebRequestSession
$loginBody = @{ account = $Account; password = $Password } | ConvertTo-Json
Invoke-WebRequest -Uri "$BaseUrl/api/auth/login" -Method Post -ContentType "application/json" `
    -Body $loginBody -WebSession $webSession -UseBasicParsing | Out-Null

$qTitle = [Uri]::EscapeDataString("教材")
$qCalculator = [Uri]::EscapeDataString("计算器")
$qRailway = [Uri]::EscapeDataString("铁道校区")
$qMissing = [Uri]::EscapeDataString("不存在XYZ")
$qInvalidSort = [Uri]::EscapeDataString("invalid desc; drop table t_item")
$cases = [ordered]@{
    "default"              = "/api/items/search"
    "keyword-title"        = "/api/items/search?keyword=$qTitle"
    "keyword-description"  = "/api/items/search?keyword=$qCalculator"
    "category-default"     = "/api/items/search?categoryId=13"
    "category-price"       = "/api/items/search?categoryId=13&sort=price%20asc"
    "price-sort"           = "/api/items/search?sort=price%20asc"
    "credit-sort"          = "/api/items/search?sort=credit%20desc"
    "combined-zero"        = "/api/items/search?keyword=$qTitle&categoryId=13&conditionLevel=9&minPrice=50&maxPrice=500&campus=$qRailway"
    "campus-filter"        = "/api/items/search?campus=$qRailway"
    "condition-price-zero" = "/api/items/search?conditionLevel=9&minPrice=100&maxPrice=300"
    "deep-default"         = "/api/items/search?pageNum=4000"
    "deep-price"           = "/api/items/search?pageNum=4000&sort=price%20asc"
    "no-match"             = "/api/items/search?keyword=$qMissing"
    "invalid-sort"         = "/api/items/search?sort=$qInvalidSort"
}

function Invoke-Probe {
    param([string]$RelativeUri)
    $watch = [Diagnostics.Stopwatch]::StartNew()
    $response = Invoke-WebRequest -Uri ($BaseUrl + $RelativeUri) -WebSession $webSession `
        -UseBasicParsing -TimeoutSec 30
    $watch.Stop()
    $payload = $response.Content | ConvertFrom-Json
    $items = @($payload.data.list)
    return [ordered]@{
        totalMs = [Math]::Round($watch.Elapsed.TotalMilliseconds, 1)
        httpStatus = [int]$response.StatusCode
        code = $payload.code
        total = $payload.data.total
        pageNum = $payload.data.pageNum
        pageSize = $payload.data.pageSize
        returned = $items.Count
        firstId = if ($items.Count -gt 0) { $items[0].id } else { $null }
        emptyReason = $payload.data.emptyReason
        emptyReasonLabel = $payload.data.emptyReasonLabel
    }
}

$results = @()
foreach ($entry in $cases.GetEnumerator()) {
    Invoke-Probe $entry.Value | Out-Null
    $runsMs = @()
    $last = $null
    for ($i = 0; $i -lt $Runs; $i++) {
        $last = Invoke-Probe $entry.Value
        $runsMs += $last.totalMs
    }
    $sorted = @($runsMs | Sort-Object)
    $results += [ordered]@{
        case = $entry.Key
        request = $entry.Value
        runsMs = $runsMs
        minMs = $sorted[0]
        medianMs = $sorted[[int][Math]::Floor($sorted.Count / 2)]
        maxMs = $sorted[$sorted.Count - 1]
        httpStatus = $last.httpStatus
        code = $last.code
        total = $last.total
        returned = $last.returned
        firstId = $last.firstId
        emptyReason = $last.emptyReason
        emptyReasonLabel = $last.emptyReasonLabel
    }
    Write-Output ("{0,-22} min={1,6}ms max={2,6}ms total={3} returned={4} emptyReason={5}" -f `
        $entry.Key, $sorted[0], $sorted[$sorted.Count - 1], $last.total, $last.returned, $last.emptyReason)
}

$report = [ordered]@{
    measuredAt = (Get-Date).ToString("yyyy-MM-dd HH:mm:ss zzz")
    baseUrl = $BaseUrl
    runsPerCase = $Runs
    warmupPerCase = 1
    results = $results
}
if ($OutputPath) {
    $json = $report | ConvertTo-Json -Depth 8
    if ([IO.Path]::IsPathRooted($OutputPath)) {
        $fullOutputPath = [IO.Path]::GetFullPath($OutputPath)
    } else {
        $fullOutputPath = [IO.Path]::GetFullPath((Join-Path (Get-Location).Path $OutputPath))
    }
    [IO.File]::WriteAllText($fullOutputPath, $json, (New-Object System.Text.UTF8Encoding($false)))
}
