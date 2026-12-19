# M11 数据看板与日聚合任务 验收脚本
# 用法（项目根目录）：powershell -ExecutionPolicy Bypass -File scripts\acceptance_dashboard.ps1
# 前置：Tomcat 已加载最新 loop.war，http://127.0.0.1:8080/loop/api/health 可访问；本机 mysql57 可用。
param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/loop/api',
    [string]$AdminAccount = 'admin',
    [string]$StudentAccount = 'student01',
    [string]$Password = '123456',
    [string]$MysqlPath = ''
)

if ([string]::IsNullOrEmpty($MysqlPath)) {
    $MysqlPath = Join-Path $PSScriptRoot '..\mysql57\bin\mysql.exe'
}

$ErrorActionPreference = 'Continue'
$script:Pass = 0
$script:Fail = 0

function Ok([string]$Name) {
    $script:Pass++
    Write-Host "  OK   $Name" -ForegroundColor Green
}

function Bad([string]$Name, [string]$Detail) {
    $script:Fail++
    Write-Host "  FAIL $Name :: $Detail" -ForegroundColor Red
}

function CheckEq([string]$Name, $Expected, $Actual) {
    if ("$Expected" -eq "$Actual") { Ok $Name } else { Bad $Name "expected=[$Expected] actual=[$Actual]" }
}

function CheckTrue([string]$Name, [bool]$Condition, [string]$Detail = '') {
    if ($Condition) { Ok $Name } else { Bad $Name $Detail }
}

function New-ResponseSession {
    return New-Object Microsoft.PowerShell.Commands.WebRequestSession
}

function Invoke-Json {
    param([string]$Method = 'Get', [string]$Path, $Session, [string]$JsonBody = $null)
    try {
        $reqArgs = @{ Uri = $BaseUrl + $Path; Method = $Method; UseBasicParsing = $true; ErrorAction = 'Stop' }
        if ($null -ne $Session) { $reqArgs.WebSession = $Session }
        if (-not [string]::IsNullOrEmpty($JsonBody)) {
            $reqArgs.ContentType = 'application/json; charset=utf-8'
            $reqArgs.Body = [Text.Encoding]::UTF8.GetBytes($JsonBody)
        }
        $resp = Invoke-WebRequest @reqArgs
        return ($resp.Content | ConvertFrom-Json)
    } catch {
        Bad "$Method $Path (HTTP 调用)" $_.Exception.Message
        return $null
    }
}

function Login([string]$Account) {
    $session = New-ResponseSession
    $body = @{ account = $Account; password = $Password } | ConvertTo-Json -Compress
    $r = Invoke-Json -Method 'Post' -Path '/auth/login' -Session $session -JsonBody $body
    if ($null -eq $r) { return $null }
    CheckEq "登录 $Account code=0" 0 $r.code
    return $session
}

function SqlValue([string]$Query) {
    $global:LASTEXITCODE = 0
    $out = & $script:MysqlPath -uroot -proot --default-character-set=utf8mb4 campus_loop -N -B -e $Query 2>$null
    if ($LASTEXITCODE -ne 0) { throw "mysql 执行失败 (exit=$LASTEXITCODE): $Query" }
    return ((@($out) | ForEach-Object { "$_" }) -join "`n").Trim()
}

function RoundRate([decimal]$Numerator, [decimal]$Denominator) {
    if ($Denominator -le 0) { return [decimal]0 }
    return [math]::Round($Numerator * 100 / $Denominator, 2, [MidpointRounding]::AwayFromZero)
}

function ExpectedCounts([string]$Day) {
    # 五项口径直接从明细表计算，用于和 t_stat_daily / 接口返回对账
    $q = @"
SELECT
 (SELECT COUNT(*) FROM t_item WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)),
 (SELECT COUNT(*) FROM t_order WHERE order_status=3 AND finish_time >= '$Day' AND finish_time < DATE_ADD('$Day', INTERVAL 1 DAY)),
 (SELECT COUNT(*) FROM t_donation_audit WHERE audit_result=1 AND audit_time >= '$Day' AND audit_time < DATE_ADD('$Day', INTERVAL 1 DAY)),
 (SELECT COUNT(*) FROM t_order WHERE order_status=5 AND finish_time >= '$Day' AND finish_time < DATE_ADD('$Day', INTERVAL 1 DAY)),
 (SELECT COUNT(*) FROM (
    SELECT owner_id AS uid FROM t_item WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
    UNION SELECT initiator_id FROM t_order WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
    UNION SELECT receiver_id FROM t_order WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
    UNION SELECT donor_id FROM t_donation WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
    UNION SELECT from_user_id FROM t_review WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
    UNION SELECT user_id FROM t_credit_log WHERE created_at >= '$Day' AND created_at < DATE_ADD('$Day', INTERVAL 1 DAY)
 ) u WHERE u.uid > 0)
"@
    $v = (SqlValue $q) -split "`t"
    return @{
        Publish = [long]$v[0]; Deal = [long]$v[1]; Donation = [long]$v[2]
        Breach = [long]$v[3]; Active = [long]$v[4]
    }
}

function CheckTrendShape([string]$Label, $Data, [int]$Days, [datetime]$EndDate) {
    $dates = @($Data.dates)
    $publish = @($Data.publishSeries)
    $deal = @($Data.dealSeries)
    $points = @($Data.points)
    $expectedStart = $EndDate.AddDays(-($Days - 1)).ToString('yyyy-MM-dd')
    CheckEq "$Label days=$Days" $Days $Data.days
    CheckEq "$Label 日期数=$Days" $Days $dates.Count
    CheckEq "$Label 发布序列长度=$Days" $Days $publish.Count
    CheckEq "$Label 成交序列长度=$Days" $Days $deal.Count
    CheckEq "$Label points 长度=$Days" $Days $points.Count
    CheckEq "$Label startDate" $expectedStart $Data.startDate
    CheckEq "$Label endDate" $EndDate.ToString('yyyy-MM-dd') $Data.endDate
    CheckEq "$Label dates[0]" $expectedStart $dates[0]
    CheckEq "$Label dates[-1]" $EndDate.ToString('yyyy-MM-dd') $dates[-1]
    $contiguous = $true
    $aligned = $true
    for ($i = 0; $i -lt $Days; $i++) {
        if ("$($dates[$i])" -ne $EndDate.AddDays(-($Days - 1 - $i)).ToString('yyyy-MM-dd')) { $contiguous = $false }
        if ("$($points[$i].date)" -ne "$($dates[$i])" -or "$($points[$i].publishCount)" -ne "$($publish[$i])" -or "$($points[$i].dealCount)" -ne "$($deal[$i])") { $aligned = $false }
    }
    CheckTrue "$Label 日期连续升序" $contiguous
    CheckTrue "$Label points/series 逐点对齐" $aligned
}

Write-Host "== M11 数据看板验收 ==" -ForegroundColor Cyan
$admin = Login $AdminAccount
$student = Login $StudentAccount
if ($null -eq $admin -or $null -eq $student) { Write-Host '登录失败，终止'; exit 1 }

$yesterday = (Get-Date).Date.AddDays(-1)
$today = (Get-Date).Date

Write-Host "`n-- 1. 总览与指标口径 --"
$ov = Invoke-Json -Path '/dashboard/overview' -Session $admin
if ($null -ne $ov) {
    CheckEq 'overview code=0' 0 $ov.code
    CheckEq 'overview message=ok' 'ok' $ov.message
    $ovData = $ov.data
    foreach ($f in @('statDate', 'publishCount', 'dealCount', 'dealRate', 'donationCount', 'breachRate', 'activeUserCount', 'updatedAt', 'meta')) {
        CheckTrue "overview.data 含 $f" ($null -ne $ovData.PSObject.Properties[$f])
    }
    foreach ($m in @('publishCount', 'dealCount', 'dealRate', 'donationCount', 'breachRate', 'activeUserCount')) {
        $text = "$($ovData.meta.$m)"
        CheckTrue "overview.meta.$m 非空且含中文口径" ($text.Length -gt 10)
    }
    $statDate = [datetime]::ParseExact("$($ovData.statDate)", 'yyyy-MM-dd', [Globalization.CultureInfo]::InvariantCulture)
    CheckTrue 'overview.statDate 不晚于昨日' ($statDate -le $yesterday) "statDate=$($ovData.statDate)"

    if (Test-Path $MysqlPath) {
        $script:MysqlPath = (Resolve-Path $MysqlPath).Path
        # 捐赠审核事件表：已审核申请必须一一对应，看板捐赠量只读 audit_time + audit_result=1
        $missingAudit = [int](SqlValue "SELECT COUNT(*) FROM t_donation d LEFT JOIN t_donation_audit a ON a.donation_id = d.id WHERE d.status IN (1,2) AND a.donation_id IS NULL")
        CheckEq '已审核捐赠均有审核事件' 0 $missingAudit
        $auditMismatch = [int](SqlValue "SELECT COUNT(*) FROM t_donation d JOIN t_donation_audit a ON a.donation_id = d.id WHERE a.audit_result <> d.status")
        CheckEq '审核事件结果与捐赠状态一致' 0 $auditMismatch
        $auditOrphan = [int](SqlValue "SELECT COUNT(*) FROM t_donation_audit a LEFT JOIN t_donation d ON d.id = a.donation_id WHERE d.id IS NULL OR d.status NOT IN (1,2)")
        CheckEq '审核事件无孤立或待审核记录' 0 $auditOrphan
        $approvedCount = [int](SqlValue "SELECT COUNT(*) FROM t_donation WHERE status=1")
        $approvedAuditCount = [int](SqlValue "SELECT COUNT(*) FROM t_donation_audit WHERE audit_result=1")
        CheckEq '通过捐赠数与审核通过事件数一致' $approvedCount $approvedAuditCount
        $exp = ExpectedCounts $ovData.statDate
        CheckEq 'T-1 发布量与明细一致' $exp.Publish $ovData.publishCount
        CheckEq 'T-1 成交量与明细一致' $exp.Deal $ovData.dealCount
        CheckEq 'T-1 捐赠量与明细一致' $exp.Donation $ovData.donationCount
        CheckEq 'T-1 活跃用户数与明细一致' $exp.Active $ovData.activeUserCount
        CheckTrue 'T-1 成交率两位小数(四舍五入/零分母0)' ((RoundRate $exp.Deal $exp.Publish) -eq ([decimal]$ovData.dealRate)) "expected=$(RoundRate $exp.Deal $exp.Publish) actual=$($ovData.dealRate)"
        CheckTrue 'T-1 违约率两位小数(四舍五入/零分母0)' ((RoundRate $exp.Breach ($exp.Deal + $exp.Breach)) -eq ([decimal]$ovData.breachRate)) "expected=$(RoundRate $exp.Breach ($exp.Deal + $exp.Breach)) actual=$($ovData.breachRate)"
    } else {
        Write-Host "  SKIP 未找到 mysql.exe，跳过与明细表对账: $MysqlPath" -ForegroundColor Yellow
    }
}

Write-Host "`n-- 2. 趋势：7/30/90/缺省 与 非法 days --"
$t7 = Invoke-Json -Path '/dashboard/trend?days=7' -Session $admin
if ($null -ne $t7) {
    CheckEq 'trend days=7 code=0' 0 $t7.code
    CheckTrendShape 'trend' $t7.data 7 $yesterday
    CheckTrue 'trend days=7 meta 四键' ((@('publishCount', 'dealCount', 'zeroFill', 'range') | Where-Object { $null -eq $t7.data.meta.PSObject.Properties[$_] } | Measure-Object).Count -eq 0)
    CheckTrue 'trend.updatedAt 非空或全无汇总' ($null -ne $t7.data.PSObject.Properties['updatedAt'])
}
$t30 = Invoke-Json -Path '/dashboard/trend?days=30' -Session $admin
if ($null -ne $t30) { CheckEq 'trend days=30 code=0' 0 $t30.code; CheckTrendShape 'trend' $t30.data 30 $yesterday }
$tDefault = Invoke-Json -Path '/dashboard/trend' -Session $admin
if ($null -ne $tDefault) { CheckEq 'trend 缺省 code=0' 0 $tDefault.code; CheckTrendShape 'trend' $tDefault.data 30 $yesterday }
$t90 = Invoke-Json -Path '/dashboard/trend?days=90' -Session $admin
if ($null -ne $t90) { CheckEq 'trend days=90 code=0' 0 $t90.code; CheckTrendShape 'trend' $t90.data 90 $yesterday }
foreach ($badDays in @(0, 91, -1)) {
    $r = Invoke-Json -Path "/dashboard/trend?days=$badDays" -Session $admin
    if ($null -ne $r) {
        CheckEq "trend days=$badDays code=20001" 20001 $r.code
        CheckEq "trend days=$badDays message" 'days 必须在 1~90 之间' $r.message
        CheckTrue "trend days=$badDays data=null" ($null -eq $r.data)
    }
}

Write-Host "`n-- 3. 角色与登录拦截 --"
$sov = Invoke-Json -Path '/dashboard/overview' -Session $student
if ($null -ne $sov) { CheckEq 'student overview code=10002' 10002 $sov.code; CheckTrue 'student overview data=null' ($null -eq $sov.data) }
$str = Invoke-Json -Path '/dashboard/trend?days=7' -Session $student
if ($null -ne $str) { CheckEq 'student trend code=10002' 10002 $str.code }
$sa = Invoke-Json -Method 'Post' -Path '/dashboard/aggregate' -Session $student
if ($null -ne $sa) { CheckEq 'student aggregate code=10002' 10002 $sa.code }
$anon = Invoke-Json -Path '/dashboard/overview' -Session (New-ResponseSession)
if ($null -ne $anon) { CheckEq '未登录 overview code=10001' 10001 $anon.code }
$anonA = Invoke-Json -Method 'Post' -Path '/dashboard/aggregate' -Session (New-ResponseSession)
if ($null -ne $anonA) { CheckEq '未登录 aggregate code=10001' 10001 $anonA.code }
$todayText = $today.ToString('yyyy-MM-dd')
$rToday = Invoke-Json -Method 'Post' -Path "/dashboard/aggregate?date=$todayText" -Session $admin
if ($null -ne $rToday) { CheckEq 'aggregate 今日 code=20001' 20001 $rToday.code }

Write-Host "`n-- 4. 手动聚合幂等 + 与明细表对账 --"
if (-not (Test-Path $MysqlPath)) {
    Write-Host '  SKIP 未找到 mysql.exe，跳过聚合幂等验收' -ForegroundColor Yellow
} else {
    $target = SqlValue "SELECT IFNULL(DATE_FORMAT(MAX(finish_time), '%Y-%m-%d'), '') FROM t_order WHERE order_status IN (3,5) AND finish_time IS NOT NULL AND finish_time < CURDATE()"
    if ([string]::IsNullOrWhiteSpace($target)) { $target = $yesterday.ToString('yyyy-MM-dd') }
    Write-Host "  选取有成交/违约明细的日期: $target"
    $beforeTotal = [int](SqlValue 'SELECT COUNT(*) FROM t_stat_daily')
    $beforeCreated = SqlValue "SELECT IFNULL(DATE_FORMAT(MAX(created_at), '%Y-%m-%d %H:%i:%s'), '') FROM t_stat_daily WHERE stat_date='$target'"

    $a1 = Invoke-Json -Method 'Post' -Path "/dashboard/aggregate?date=$target" -Session $admin
    if ($null -ne $a1) { CheckEq '第一次 aggregate code=0' 0 $a1.code; CheckTrue 'aggregate 返回 overview 结构' ($null -ne $a1.data -and $null -ne $a1.data.PSObject.Properties['publishCount']) }
    $row1 = SqlValue "SELECT CONCAT_WS('|', publish_count, deal_count, donation_count, breach_count, active_user_count, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s'), DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s')) FROM t_stat_daily WHERE stat_date='$target'"
    $p1 = $row1 -split '\|'
    CheckEq '聚合后该日恰有一行' 1 ([int](SqlValue "SELECT COUNT(*) FROM t_stat_daily WHERE stat_date='$target'"))
    $exp = ExpectedCounts $target
    CheckTrue '聚合行字段完整(7列)' ($p1.Count -eq 7) "row=$row1"
    CheckEq '聚合 publish_count=明细' $exp.Publish $p1[0]
    CheckEq '聚合 deal_count=明细' $exp.Deal $p1[1]
    CheckEq '聚合 donation_count=明细' $exp.Donation $p1[2]
    CheckEq '聚合 breach_count=明细' $exp.Breach $p1[3]
    CheckEq '聚合 active_user_count=明细' $exp.Active $p1[4]
    $after1Total = [int](SqlValue 'SELECT COUNT(*) FROM t_stat_daily')
    if ([string]::IsNullOrEmpty($beforeCreated)) { CheckEq '首次聚合只新增一行' ($beforeTotal + 1) $after1Total } else { CheckEq '已存在则覆盖不新增行' $beforeTotal $after1Total }

    Start-Sleep -Milliseconds 1100
    $a2 = Invoke-Json -Method 'Post' -Path "/dashboard/aggregate?date=$target" -Session $admin
    if ($null -ne $a2) { CheckEq '第二次 aggregate code=0' 0 $a2.code }
    $row2 = SqlValue "SELECT CONCAT_WS('|', publish_count, deal_count, donation_count, breach_count, active_user_count, DATE_FORMAT(created_at, '%Y-%m-%d %H:%i:%s'), DATE_FORMAT(updated_at, '%Y-%m-%d %H:%i:%s')) FROM t_stat_daily WHERE stat_date='$target'"
    $p2 = $row2 -split '\|'
    $after2Total = [int](SqlValue 'SELECT COUNT(*) FROM t_stat_daily')
    CheckEq '二次聚合后总行数不变' $after1Total $after2Total
    CheckEq '二次聚合后该日仍一行' 1 ([int](SqlValue "SELECT COUNT(*) FROM t_stat_daily WHERE stat_date='$target'"))
    CheckEq '重复聚合计数完全一致' (($p1[0..4]) -join ',') (($p2[0..4]) -join ',')
    CheckEq '重复聚合 created_at 保留首次值' $p1[5] $p2[5]

    $span = ($yesterday - [datetime]::ParseExact($target, 'yyyy-MM-dd', [Globalization.CultureInfo]::InvariantCulture)).Days + 1
    if ($null -ne $t90 -and $span -ge 1 -and $span -le 90) {
        $pt = @($t90.data.points) | Where-Object { "$($_.date)" -eq "$target" } | Select-Object -First 1
        CheckTrue "90 天趋势含 $target 点" ($null -ne $pt)
        if ($null -ne $pt) {
            CheckEq "趋势 $target publishCount=聚合值" $p1[0] $pt.publishCount
            CheckEq "趋势 $target dealCount=聚合值" $p1[1] $pt.dealCount
        }
    }
}

Write-Host "`n== 验收结果: PASS=$($script:Pass) FAIL=$($script:Fail) ==" -ForegroundColor Cyan
if ($script:Fail -gt 0) { exit 1 } else { exit 0 }
