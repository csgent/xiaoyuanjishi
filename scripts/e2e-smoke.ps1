# 核心闭环端到端冒烟：发布 → 审核 → 首页/搜索 → 交换下单 → 确认 → 面交预约 → 核销 → 完成/信用/通知
# 用法（项目根目录）：
#   powershell -ExecutionPolicy Bypass -File scripts\e2e-smoke.ps1
# 前置：Tomcat 已加载最新 loop.war，http://127.0.0.1:8080/loop/api/health 可访问；本机 mysql57 可用。
# 说明：脚本会新建两件带 QA_E2E 标记的物品并走完整条链路，结尾 finally 中恢复信用分并清理本次产生的全部数据（-KeepData 可保留现场）。
param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/loop',
    [string]$StudentAccount = 'student01',
    [string]$PartnerAccount = 'club01',
    [string]$SellerAccount = 'club02',
    [string]$AdminAccount = 'admin',
    [string]$Password = '123456',
    [string]$MysqlPath = '',
    [switch]$KeepData
)

$script:ApiBase = $BaseUrl.TrimEnd('/') + '/api'
if ([string]::IsNullOrEmpty($MysqlPath)) {
    $MysqlPath = Join-Path $PSScriptRoot '..\mysql57\bin\mysql.exe'
}
$script:MysqlPath = $MysqlPath
$env:MYSQL_PWD = 'root'
# Windows PowerShell 5.1 管道给原生进程默认用 ANSI 编码，这里显式用 UTF-8，避免中文 SQL 条件匹配失败
$OutputEncoding = New-Object System.Text.UTF8Encoding($false)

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

function Invoke-Json {
    param([string]$Method = 'Get', [string]$Path, $Session, [string]$JsonBody = $null)
    try {
        $reqArgs = @{ Uri = $script:ApiBase + $Path; Method = $Method; UseBasicParsing = $true; ErrorAction = 'Stop' }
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
    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
    $body = @{ account = $Account; password = $Password } | ConvertTo-Json -Compress
    $r = Invoke-Json -Method 'Post' -Path '/auth/login' -Session $session -JsonBody $body
    if ($null -eq $r) { return $null }
    CheckEq "登录 $Account code=0" 0 $r.code
    if ($r.code -ne 0) { return $null }
    return $session
}

function SqlExec([string]$Query) {
    $out = $Query | & $script:MysqlPath --host=127.0.0.1 --port=3306 --user=root --database=campus_loop --default-character-set=utf8mb4 2>$null
    if ($LASTEXITCODE -ne 0) { Write-Host "  WARN mysql 执行失败: $Query" -ForegroundColor Yellow }
}

function To-Json([hashtable]$Body) {
    return ($Body | ConvertTo-Json -Compress)
}

$marker = 'QA_E2E_' + (Get-Date -Format 'yyyyMMddHHmmss') + '_' + (Get-Random -Minimum 1000 -Maximum 9999)
$itemA = 0
$itemB = 0
$orderId = 0
$orderNo = ''
$slotStart = ''
$place = '图书馆门口'
$today = Get-Date

Write-Host "== E2E 冒烟 marker=$marker =="

try {
    $health = Invoke-Json -Method 'Get' -Path '/health'
    if ($null -eq $health) { throw '健康检查失败，服务未启动' }
    CheckEq '健康检查 code=0' 0 $health.code

    $student = Login $StudentAccount
    $partner = Login $PartnerAccount
    $seller = Login $SellerAccount
    $admin = Login $AdminAccount
    if ($null -eq $student -or $null -eq $partner -or $null -eq $seller -or $null -eq $admin) { throw '登录失败，终止' }

    # 1. 发布（两件互换物品，均由脚本新建，避免污染演示数据）
    # 注：club01 与 club02 在售数均在限额内；student01 历史测试数据已有 13 件在售（超限额 10），不用于发布。
    $bodyA = To-Json @{
        title = "$marker 交换物品A"; categoryId = 1; conditionLevel = '9成新'; tradeMode = 'exchange';
        expectItem = '均可'; price = 0; campus = '本部'; tradePlace = '图书馆门口';
        description = 'E2E 冒烟测试物品 A，完成后自动清理。'; images = @()
    }
    $pubA = Invoke-Json -Method 'Post' -Path '/items' -Session $seller -JsonBody $bodyA
    CheckEq "$SellerAccount 发布物品 A code=0" 0 $pubA.code
    if ($pubA.code -eq 0) { $itemA = [int]$pubA.data }
    CheckTrue '物品 A 返回新 id' ($itemA -gt 0) "data=$($pubA.data)"

    $bodyB = To-Json @{
        title = "$marker 交换物品B"; categoryId = 1; conditionLevel = '8成新'; tradeMode = 'exchange';
        expectItem = '均可'; price = 0; campus = '本部'; tradePlace = '图书馆门口';
        description = 'E2E 冒烟测试物品 B，完成后自动清理。'; images = @()
    }
    $pubB = Invoke-Json -Method 'Post' -Path '/items' -Session $partner -JsonBody $bodyB
    CheckEq 'club01 发布物品 B code=0' 0 $pubB.code
    if ($pubB.code -eq 0) { $itemB = [int]$pubB.data }
    CheckTrue '物品 B 返回新 id' ($itemB -gt 0) "data=$($pubB.data)"

    $newDetail = Invoke-Json -Method 'Get' -Path "/items/$itemA" -Session $seller
    CheckEq '新发布物品初始为待审核(0)' 0 $newDetail.data.status

    # 2. 管理端审核通过
    foreach ($id in @($itemA, $itemB)) {
        if ($id -le 0) { continue }
        $audit = Invoke-Json -Method 'Post' -Path "/admin/items/$id/audit" -Session $admin -JsonBody (To-Json @{ approved = $true; reason = 'E2E 冒烟审核通过' })
        CheckEq "审核通过物品 $id code=0" 0 $audit.code
    }

    # 3. 首页真实流 & 搜索可见
    $feed = Invoke-Json -Method 'Get' -Path '/items?pageNum=1&pageSize=50&mode=all' -Session $student
    CheckTrue '首页物品流包含新审核物品 A' (@($feed.data.list | Where-Object { $_.id -eq $itemA }).Count -ge 1) '未在 /api/items 列表中找到 A'
    CheckTrue '首页物品流包含新审核物品 B' (@($feed.data.list | Where-Object { $_.id -eq $itemB }).Count -ge 1) '未在 /api/items 列表中找到 B'

    $search = Invoke-Json -Method 'Get' -Path ("/items/search?keyword=" + [Uri]::EscapeDataString($marker)) -Session $student
    CheckTrue '搜索能命中新审核物品 A' (@($search.data.list | Where-Object { $_.id -eq $itemB }).Count -ge 1 -or @($search.data.list | Where-Object { $_.id -eq $itemA }).Count -ge 1) "total=$($search.data.total)"

    # 4. 交换下单（club01 用 B 换 club02 的 A）
    $ex = Invoke-Json -Method 'Post' -Path '/orders/exchange' -Session $partner -JsonBody (To-Json @{ myItemId = $itemB; targetItemId = $itemA })
    CheckEq '发起交换 code=0' 0 $ex.code
    if ($ex.code -eq 0) {
        $orderId = [int]$ex.data.id
        $orderNo = [string]$ex.data.orderNo
        CheckEq '交换单初始状态=待确认(0)' 0 $ex.data.orderStatus
    }

    # 5. 接收方确认
    if ($orderId -gt 0) {
        $confirm = Invoke-Json -Method 'Post' -Path "/orders/$orderId/confirm" -Session $seller -JsonBody '{}'
        CheckEq '接收方确认流转单 code=0' 0 $confirm.code
    }

    # 6. 创建面交预约
    $day = $today.AddDays(1).ToString('yyyy-MM-dd')
    $minute = @('05', '15', '25', '35', '45')[(Get-Random -Minimum 0 -Maximum 5)]
    $slotStart = "$day 10:$minute"
    $slotEnd = "$day 11:$minute"
    $verifyCode = ''
    if ($orderId -gt 0) {
        $ap = Invoke-Json -Method 'Post' -Path '/appointments' -Session $seller -JsonBody (To-Json @{ orderId = $orderId; slotStart = $slotStart; slotEnd = $slotEnd; place = $place })
        CheckEq '创建面交预约 code=0' 0 $ap.code
        if ($ap.code -eq 0) { $verifyCode = [string]$ap.data.verifyCode }
        CheckTrue '预约返回核销码' (-not [string]::IsNullOrEmpty($verifyCode))
    }

    # 7. 对方核销 → 订单完成
    if (-not [string]::IsNullOrEmpty($verifyCode)) {
        $verify = Invoke-Json -Method 'Post' -Path '/appointments/verify' -Session $partner -JsonBody (To-Json @{ verifyCode = $verifyCode })
        CheckEq '核销面交预约 code=0' 0 $verify.code
        CheckEq '核销后预约状态=已完成(1)' 1 $verify.data.status
    }

    # 8. 双向验证：订单完成、信用 +5、完成通知
    if ($orderId -gt 0) {
        $seen = $false
        foreach ($pair in @(@($PartnerAccount, $partner), @($SellerAccount, $seller))) {
            $account = $pair[0]; $session = $pair[1]
            $mine = Invoke-Json -Method 'Get' -Path '/orders/mine?status=3&pageNum=1' -Session $session
            $hit = @($mine.data.list | Where-Object { $_.id -eq $orderId })
            CheckTrue "$account 的已完成流转单包含该订单" ($hit.Count -ge 1)
            if ($hit.Count -ge 1) { CheckEq "$account 订单状态=已完成(3)" 3 $hit[0].orderStatus }

            $logs = Invoke-Json -Method 'Get' -Path '/credits/logs?pageNum=1&pageSize=20' -Session $session
            $creditHit = @($logs.data.list | Where-Object { $_.bizNo -eq $orderNo -and $_.changeValue -eq 5 })
            CheckTrue "$account 信用流水有本单 +5" ($creditHit.Count -ge 1) "orderNo=$orderNo"
            if ($creditHit.Count -ge 1) { CheckEq "$account 信用规则=FINISH" 'FINISH' $creditHit[0].ruleCode }

            $msgs = Invoke-Json -Method 'Get' -Path '/messages?pageNum=1&pageSize=20' -Session $session
            $msgHit = @($msgs.data.list | Where-Object { $_.bizNo -eq $orderNo -and $_.templateCode -eq 'ORDER_DONE' })
            CheckTrue "$account 收到 ORDER_DONE 通知" ($msgHit.Count -ge 1) "orderNo=$orderNo"
            $unread = Invoke-Json -Method 'Get' -Path '/messages/unread-count' -Session $session
            CheckTrue "$account 未读数 > 0" ([int]$unread.data.unreadCount -gt 0) "unread=$($unread.data.unreadCount)"
        }

        $detailA = Invoke-Json -Method 'Get' -Path "/items/$itemA" -Session $seller
        $detailB = Invoke-Json -Method 'Get' -Path "/items/$itemB" -Session $partner
        CheckEq '完成后物品 A 变为已下架(3)' 3 $detailA.data.status
        CheckEq '完成后物品 B 变为已下架(3)' 3 $detailB.data.status
    }
}
finally {
    if (-not $KeepData) {
        Write-Host '== 清理 E2E 测试数据 =='
        if (-not [string]::IsNullOrEmpty($orderNo)) {
            SqlExec "UPDATE t_user u JOIN (SELECT user_id, SUM(change_value) d FROM t_credit_log WHERE biz_no='$orderNo' GROUP BY user_id) x ON u.id=x.user_id SET u.credit_score = u.credit_score - x.d;"
            SqlExec "DELETE FROM t_credit_log WHERE biz_no='$orderNo';"
            SqlExec "DELETE FROM t_message WHERE biz_no='$orderNo';"
        }
        foreach ($id in @($itemA, $itemB)) {
            if ($id -gt 0) {
                SqlExec "DELETE FROM t_message WHERE biz_no='AUDIT_ITEM_$id';"
                SqlExec "DELETE FROM t_oper_log WHERE oper_type='ITEM_AUDIT' AND oper_desc LIKE '%#$id%';"
            }
        }
        if ($orderId -gt 0) {
            SqlExec "DELETE FROM t_appointment WHERE order_id=$orderId;"
            SqlExec "DELETE FROM t_order WHERE id=$orderId;"
        }
        if (-not [string]::IsNullOrEmpty($slotStart)) {
            SqlExec "UPDATE t_appointment_slot SET booked = booked - 1 WHERE slot_start='$slotStart' AND place='$place';"
            SqlExec 'DELETE FROM t_appointment_slot WHERE booked <= 0;'
        }
        foreach ($id in @($itemA, $itemB)) {
            if ($id -gt 0) {
                SqlExec "DELETE FROM t_item_image WHERE item_id=$id;"
                SqlExec "DELETE FROM t_item WHERE id=$id;"
            }
        }
    } else {
        Write-Host "保留现场：itemA=$itemA itemB=$itemB orderId=$orderId orderNo=$orderNo"
    }
}

Write-Host ("== E2E 结果: PASS={0} FAIL={1} ==" -f $script:Pass, $script:Fail)
if ($script:Fail -gt 0) { exit 1 } else { exit 0 }
