# API-41 待审列表 / API-42 批量通过、单条驳回 / API-43 举报处置 验收脚本
# 用法（项目根目录）：powershell -ExecutionPolicy Bypass -File scripts\acceptance_admin_audit.ps1
# 前置：Tomcat 已加载最新 loop.war，http://127.0.0.1:8080/loop/api/health 可访问；本机 mysql57 可用。
# 说明：脚本会写入带 QA_AUDIT 标记的测试物品、举报、流水与消息，并在结尾 finally 中清理并恢复测试用户信用分。
param(
    [string]$BaseUrl = 'http://127.0.0.1:8080/loop/api',
    [string]$AdminAccount = 'admin',
    [string]$StudentAccount = 'student01',
    [string]$ReporterAccount = 'club01',
    [string]$Password = '123456',
    [string]$MysqlPath = ''
)

if ([string]::IsNullOrEmpty($MysqlPath)) {
    $MysqlPath = Join-Path $PSScriptRoot '..\mysql57\bin\mysql.exe'
}
$script:MysqlPath = $MysqlPath

$ErrorActionPreference = 'Continue'
$script:Pass = 0
$script:Fail = 0
$script:CreatedItemIds = New-Object System.Collections.ArrayList
$script:CreatedReportIds = New-Object System.Collections.ArrayList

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
    $session = New-Object Microsoft.PowerShell.Commands.WebRequestSession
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

function SqlExec([string]$Query) {
    $null = SqlValue $Query
}

$marker = 'QA_AUDIT_' + (Get-Date -Format 'yyyyMMddHHmmss') + '_' + (Get-Random -Minimum 1000 -Maximum 9999)
$script:Marker = $marker
$refItemId = 0

function New-TestItem([string]$Suffix, [int]$Status, [string]$CreatedAt, [int]$OwnerId) {
    $title = "$marker-$Suffix"
    $cover = "uploads/qa/$title.jpg"
    SqlExec "INSERT INTO t_item (owner_id,title,category_id,condition_level,trade_mode,price,campus,status,cover_url,created_at,updated_at) VALUES ($OwnerId,'$title',1,'九成新','consign',12.50,'主校区',$Status,'$cover','$CreatedAt','$CreatedAt')"
    $id = [int](SqlValue "SELECT id FROM t_item WHERE title='$title' ORDER BY id DESC LIMIT 1")
    SqlExec "INSERT INTO t_item_image (item_id,img_url,sort_no) VALUES ($id,'$cover',0)"
    return $id
}

function New-TestReport([int]$ItemId, [int]$ReporterId) {
    SqlExec "INSERT INTO t_report (reporter_id,target_type,target_id,reason,status) VALUES ($ReporterId,'item',$ItemId,'QA举报：疑似违规',0)"
    return [int](SqlValue "SELECT MAX(id) FROM t_report WHERE target_id=$ItemId AND reporter_id=$ReporterId")
}

function Get-ItemStatus([int]$ItemId) {
    return [int](SqlValue "SELECT status FROM t_item WHERE id=$ItemId")
}

function Get-UserCredit([int]$UserId) {
    return [int](SqlValue "SELECT credit_score FROM t_user WHERE id=$UserId")
}

function Get-ViolationCount([int]$UserId) {
    return [int](SqlValue "SELECT COUNT(*) FROM t_credit_log WHERE user_id=$UserId AND change_value < 0")
}

function Get-ListIndex($Items, [int]$ItemId) {
    for ($i = 0; $i -lt $Items.Count; $i++) {
        if ([int]$Items[$i].id -eq $ItemId) { return $i }
    }
    return -1
}

Write-Host "== API-41/42/43 待审审核与举报处置验收 (marker=$marker) ==" -ForegroundColor Cyan

$admin = Login $AdminAccount
$student = Login $StudentAccount
$reporter = Login $ReporterAccount
if ($null -eq $admin -or $null -eq $student -or $null -eq $reporter) {
    Write-Host '登录失败，终止' -ForegroundColor Red
    exit 1
}

$adminId = [int](SqlValue "SELECT id FROM t_user WHERE account='$AdminAccount'")
$studentId = [int](SqlValue "SELECT id FROM t_user WHERE account='$StudentAccount'")
$reporterId = [int](SqlValue "SELECT id FROM t_user WHERE account='$ReporterAccount'")
$adminCredit0 = Get-UserCredit $adminId
$studentCredit0 = Get-UserCredit $studentId
$studentViolation0 = Get-ViolationCount $studentId

try {
    # 确保存量库存在 REPORT_RESULT 模板（与 sql/upgrade_admin_audit.sql 等价、幂等）
    $templateSql = @'
INSERT INTO t_message (user_id,template_code,content,biz_no,is_read,created_at)
SELECT 0,'REPORT_RESULT','您提交的举报（编号 {reportId}）经核查不成立，已关闭。处置说明：{reason}。','TEMPLATE',0,'2024-01-01 00:00:00' FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM t_message WHERE user_id=0 AND biz_no='TEMPLATE' AND template_code='REPORT_RESULT')
'@
    SqlExec $templateSql
    CheckEq '消息模板 REPORT_RESULT 已就绪' 1 ([int](SqlValue "SELECT COUNT(*) FROM t_message WHERE user_id=0 AND biz_no='TEMPLATE' AND template_code='REPORT_RESULT'"))

    Write-Host "`n-- 准备验收数据（直接写库，独立于审核接口） --"
    $b1 = New-TestItem 'B1' 0 '1990-01-01 00:00:01' $studentId; [void]$script:CreatedItemIds.Add($b1)
    $b2 = New-TestItem 'B2' 0 '1990-01-01 00:00:02' $studentId; [void]$script:CreatedItemIds.Add($b2)
    $b3 = New-TestItem 'B3' 0 '1990-01-01 00:00:03' $studentId; [void]$script:CreatedItemIds.Add($b3)
    $refItemId = New-TestItem 'R0' 0 '1990-01-01 00:00:04' $studentId; [void]$script:CreatedItemIds.Add($refItemId)
    $rejectLinkedId = New-TestItem 'R1' 0 '1990-01-01 00:00:05' $studentId; [void]$script:CreatedItemIds.Add($rejectLinkedId)
    $r5 = New-TestReport $rejectLinkedId $reporterId; [void]$script:CreatedReportIds.Add($r5)
    $rejectDefaultId = New-TestItem 'R2' 0 '1990-01-01 00:00:06' $studentId; [void]$script:CreatedItemIds.Add($rejectDefaultId)
    $acceptItemId = New-TestItem 'A1' 1 '1990-01-01 00:00:07' $studentId; [void]$script:CreatedItemIds.Add($acceptItemId)
    $r7 = New-TestReport $acceptItemId $reporterId; [void]$script:CreatedReportIds.Add($r7)
    $dismissItemId = New-TestItem 'D1' 1 '1990-01-01 00:00:08' $studentId; [void]$script:CreatedItemIds.Add($dismissItemId)
    $r8 = New-TestReport $dismissItemId $reporterId; [void]$script:CreatedReportIds.Add($r8)
    $batchIds = @($b1, $b2, $b3)
    Write-Host "  测试物品: $($script:CreatedItemIds -join ',')；测试举报: $($script:CreatedReportIds -join ',')"

    Write-Host "`n-- 1. API-41 待审列表：排序、标题封面、发布人信用分与历史违规次数 --"
    $listResp = Invoke-Json -Path '/admin/items' -Session $admin
    CheckEq '待审列表 code=0' 0 $listResp.code
    CheckEq '待审列表 message=ok' 'ok' $listResp.message
    $listItems = @()
    if ($null -ne $listResp -and $null -ne $listResp.data) { $listItems = @($listResp.data.list) }
    CheckTrue '待审列表有数据' ($listItems.Count -gt 0)
    $ascending = $true
    for ($i = 1; $i -lt $listItems.Count; $i++) {
        if ("$($listItems[$i].createdAt)" -lt "$($listItems[$i-1].createdAt)") { $ascending = $false }
    }
    CheckTrue '待审列表按提交时间升序' $ascending 'createdAt 序列出现降序'
    $idx1 = Get-ListIndex $listItems $b1
    $idx2 = Get-ListIndex $listItems $b2
    $idx3 = Get-ListIndex $listItems $b3
    CheckTrue '三条待审测试物品出现在首页' ($idx1 -ge 0 -and $idx2 -ge 0 -and $idx3 -ge 0) "idx=[$idx1,$idx2,$idx3]"
    CheckTrue '待审列表按提交时间升序（B1<B2<B3）' ($idx1 -lt $idx2 -and $idx2 -lt $idx3) "idx=[$idx1,$idx2,$idx3]"
    if ($idx1 -ge 0) {
        $vo = $listItems[$idx1]
        CheckEq '待审列表返回标题' "$marker-B1" $vo.title
        CheckEq '待审列表返回封面图' "uploads/qa/$marker-B1.jpg" $vo.coverUrl
        CheckEq '待审列表返回发布人信用分' $studentCredit0 $vo.publisherCreditScore
        CheckEq '待审列表返回历史违规次数' $studentViolation0 $vo.violationCount
    }
    CheckEq '查看待审列表不改变管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    Write-Host "`n-- 2. API-42 批量通过：任一条状态变化则整批回滚 --"
    SqlExec "UPDATE t_item SET status=3 WHERE id=$b3"
    $batchBody = @{ itemIds = $batchIds; reason = '批量验收通过' } | ConvertTo-Json -Compress
    $rb = Invoke-Json -Method 'Post' -Path '/admin/items/batch-approve' -Session $admin -JsonBody $batchBody
    CheckEq '批量通过部分状态变化 code≠0' $true ($rb.code -ne 0)
    CheckEq '批量通过部分状态变化提示语' '部分物品状态已变化，请刷新' $rb.message
    CheckEq '批量通过失败后 data=null' $true ($null -eq $rb.data)
    CheckEq '失败后 B1 回滚为待审(0)' 0 (Get-ItemStatus $b1)
    CheckEq '失败后 B2 回滚为待审(0)' 0 (Get-ItemStatus $b2)
    CheckEq '失败后 B3 保持已变状态(3)' 3 (Get-ItemStatus $b3)
    $rolledBackLogs = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='ITEM_AUDIT' AND (oper_desc LIKE '%物品#$b1%' OR oper_desc LIKE '%物品#$b2%')")
    CheckEq '失败后 B1/B2 无审核流水' 0 $rolledBackLogs
    CheckEq '批量通过失败不改变管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    SqlExec "UPDATE t_item SET status=0 WHERE id=$b3"
    $okBatch = Invoke-Json -Method 'Post' -Path '/admin/items/batch-approve' -Session $admin -JsonBody $batchBody
    CheckEq '三条待审批量通过 code=0' 0 $okBatch.code
    CheckEq '批量通过后 B1=在售(1)' 1 (Get-ItemStatus $b1)
    CheckEq '批量通过后 B2=在售(1)' 1 (Get-ItemStatus $b2)
    CheckEq '批量通过后 B3=在售(1)' 1 (Get-ItemStatus $b3)
    foreach ($bid in $batchIds) {
        $logCount = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='ITEM_AUDIT' AND oper_desc LIKE '%物品#$bid%' AND oper_desc LIKE '%批量验收通过%'")
        CheckEq "批量通过物品#$bid 留存审核理由流水" 1 $logCount
    }
    CheckEq '批量通过不改变管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    Write-Host "`n-- 3. API-42 单条驳回：理由为空返回 20001；带理由写举报关联并通知发布人 --"
    $noReason = Invoke-Json -Method 'Post' -Path "/admin/items/$refItemId/reject" -Session $admin -JsonBody '{"targetStatus":3}'
    CheckEq '驳回未填理由 code=20001' 20001 $noReason.code
    CheckEq '驳回未填理由 message' '驳回理由不能为空' $noReason.message
    $blankReason = Invoke-Json -Method 'Post' -Path "/admin/items/$refItemId/reject" -Session $admin -JsonBody '{"reason":"   ","targetStatus":3}'
    CheckEq '驳回空白理由 code=20001' 20001 $blankReason.code
    $auditNoReason = Invoke-Json -Method 'Post' -Path "/admin/items/$refItemId/audit" -Session $admin -JsonBody '{"approved":false}'
    CheckEq '审核接口驳回未填理由 code=20001' 20001 $auditNoReason.code
    CheckEq '驳回被拒后物品仍为待审(0)' 0 (Get-ItemStatus $refItemId)
    $badTarget = Invoke-Json -Method 'Post' -Path "/admin/items/$refItemId/reject" -Session $admin -JsonBody '{"reason":"非法状态","targetStatus":5}'
    CheckEq '驳回目标状态非3/4 code=20001' 20001 $badTarget.code
    CheckEq '非法目标状态后物品仍为待审(0)' 0 (Get-ItemStatus $refItemId)

    $rejectReason1 = '信息虚假，依规删除'
    $rejBody1 = @{ approved = $false; reason = $rejectReason1; targetStatus = 4 } | ConvertTo-Json -Compress
    $rej1 = Invoke-Json -Method 'Post' -Path "/admin/items/$rejectLinkedId/audit" -Session $admin -JsonBody $rejBody1
    CheckEq '单条驳回（带关联举报，状态4） code=0' 0 $rej1.code
    CheckEq '单条驳回后物品状态=4（删除）' 4 (Get-ItemStatus $rejectLinkedId)
    $rv = (SqlValue "SELECT CONCAT_WS('|',status,IFNULL(handle_user,''),IFNULL(handle_remark,''),IFNULL(handled_at,'')) FROM t_report WHERE id=$r5") -split '\|'
    CheckEq '单条驳回写入举报关联：举报状态=成立(1)' '1' $rv[0]
    CheckEq '单条驳回写入举报关联：处置人=admin' 'admin' $rv[1]
    CheckEq '单条驳回写入举报关联：处置理由' $rejectReason1 $rv[2]
    CheckTrue '单条驳回写入举报关联：处置时间非空' ("$($rv[3])".Length -gt 0)
    CheckEq '单条驳回关联举报成立后发布人扣15分' ($studentCredit0 - 15) (Get-UserCredit $studentId)
    $cl5 = (SqlValue "SELECT CONCAT_WS('|',change_value,rule_code,biz_no,IFNULL(remark,'')) FROM t_credit_log WHERE user_id=$studentId AND biz_no='REPORT_$r5' ORDER BY id DESC LIMIT 1") -split '\|'
    CheckEq '单条驳回关联举报：信用流水变动值=-15' '-15' $cl5[0]
    CheckEq '单条驳回关联举报：信用流水规则=REPORT_VALID' 'REPORT_VALID' $cl5[1]
    CheckTrue '单条驳回关联举报：信用流水备注含理由' ("$($cl5[3])" -like "*$rejectReason1*") "$($cl5[3])"
    $msg5 = SqlValue "SELECT content FROM t_message WHERE user_id=$studentId AND biz_no='AUDIT_ITEM_$rejectLinkedId' ORDER BY id DESC LIMIT 1"
    CheckTrue '单条驳回通知发布人且含理由' ("$msg5" -like "*$rejectReason1*" -and "$msg5" -like '*不通过*') "msg=[$msg5]"
    $auditLog5 = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='ITEM_AUDIT' AND oper_desc LIKE '%物品#$rejectLinkedId%' AND oper_desc LIKE '%$rejectReason1%'")
    CheckEq '单条驳回留存含理由的审核流水' 1 $auditLog5
    $repLog5 = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='REPORT_HANDLE' AND oper_desc LIKE '%举报#$r5%' AND oper_desc LIKE '%$rejectReason1%'")
    CheckEq '单条驳回关联举报留存举报处置流水' 1 $repLog5
    CheckEq '单条驳回不影响管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    $rejectReason2 = '图文描述不符'
    $rejBody2 = @{ reason = $rejectReason2 } | ConvertTo-Json -Compress
    $rej2 = Invoke-Json -Method 'Post' -Path "/admin/items/$rejectDefaultId/reject" -Session $admin -JsonBody $rejBody2
    CheckEq '单条驳回（默认状态3） code=0' 0 $rej2.code
    CheckEq '单条驳回缺省目标状态=下架(3)' 3 (Get-ItemStatus $rejectDefaultId)
    $msg6 = SqlValue "SELECT content FROM t_message WHERE user_id=$studentId AND biz_no='AUDIT_ITEM_$rejectDefaultId' ORDER BY id DESC LIMIT 1"
    CheckTrue '缺省下架通知发布人且含理由' ("$msg6" -like "*$rejectReason2*" -and "$msg6" -like '*不通过并已下架*') "msg=[$msg6]"
    CheckEq '无关联举报的驳回不额外扣分' ($studentCredit0 - 15) (Get-UserCredit $studentId)
    CheckEq '单条驳回（状态3）不影响管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    Write-Host "`n-- 4. API-43 举报处置：成立扣15分并下架；不成立关闭并通知举报人 --"
    $acceptReason = '举报属实，物品违规'
    $acceptBody = @{ accepted = $true; reason = $acceptReason } | ConvertTo-Json -Compress
    $repAccept = Invoke-Json -Method 'Post' -Path "/admin/reports/$r7/handle" -Session $admin -JsonBody $acceptBody
    CheckEq '举报成立处置 code=0' 0 $repAccept.code
    CheckEq '举报成立后物品下架(3)' 3 (Get-ItemStatus $acceptItemId)
    CheckEq '举报成立后发布人再扣15分' ($studentCredit0 - 30) (Get-UserCredit $studentId)
    $cl7 = (SqlValue "SELECT CONCAT_WS('|',change_value,rule_code,biz_no,IFNULL(remark,'')) FROM t_credit_log WHERE user_id=$studentId AND biz_no='REPORT_$r7' ORDER BY id DESC LIMIT 1") -split '\|'
    CheckEq '举报成立信用流水变动值=-15' '-15' $cl7[0]
    CheckEq '举报成立信用流水规则=REPORT_VALID' 'REPORT_VALID' $cl7[1]
    CheckTrue '举报成立信用流水备注含处置理由' ("$($cl7[3])" -like "*$acceptReason*") "$($cl7[3])"
    $rv7 = (SqlValue "SELECT CONCAT_WS('|',status,IFNULL(handle_user,''),IFNULL(handle_remark,''),IFNULL(handled_at,'')) FROM t_report WHERE id=$r7") -split '\|'
    CheckEq '举报成立写举报状态=成立(1)' '1' $rv7[0]
    CheckEq '举报成立写处置人' 'admin' $rv7[1]
    CheckEq '举报成立写处置理由' $acceptReason $rv7[2]
    CheckTrue '举报成立写处置时间' ("$($rv7[3])".Length -gt 0)
    $repLog7 = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='REPORT_HANDLE' AND oper_desc LIKE '%举报#$r7%' AND oper_desc LIKE '%$acceptReason%'")
    CheckEq '举报成立可查举报处置流水' 1 $repLog7
    $offLog7 = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='ITEM_OFF_SHELF' AND oper_desc LIKE '%举报#$r7%' AND oper_desc LIKE '%物品#$acceptItemId%'")
    CheckEq '举报成立可查物品下架流水' 1 $offLog7
    CheckEq '举报成立不影响管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    $repAcceptAgain = Invoke-Json -Method 'Post' -Path "/admin/reports/$r7/handle" -Session $admin -JsonBody $acceptBody
    CheckEq '重复处置已成立举报被拒 code=90002' 90002 $repAcceptAgain.code
    CheckEq '重复处置不重复扣分' ($studentCredit0 - 30) (Get-UserCredit $studentId)
    CheckEq '重复处置不改变物品已下架状态' 3 (Get-ItemStatus $acceptItemId)

    $repNoReason = Invoke-Json -Method 'Post' -Path "/admin/reports/$r8/handle" -Session $admin -JsonBody '{"accepted":false}'
    CheckEq '举报处置未填理由 code=20001' 20001 $repNoReason.code
    CheckEq '举报处置未填理由 message' '处置理由不能为空' $repNoReason.message
    CheckEq '举报处置被拒后举报仍待处理(0)' 0 ([int](SqlValue "SELECT status FROM t_report WHERE id=$r8"))
    $dismissReason = '举报内容与事实不符'
    $dismissBody = @{ accepted = $false; reason = $dismissReason } | ConvertTo-Json -Compress
    $repDismiss = Invoke-Json -Method 'Post' -Path "/admin/reports/$r8/handle" -Session $admin -JsonBody $dismissBody
    CheckEq '举报不成立处置 code=0' 0 $repDismiss.code
    $rv8 = (SqlValue "SELECT CONCAT_WS('|',status,IFNULL(handle_user,''),IFNULL(handle_remark,''),IFNULL(handled_at,'')) FROM t_report WHERE id=$r8") -split '\|'
    CheckEq '举报不成立写举报状态=驳回(2)' '2' $rv8[0]
    CheckEq '举报不成立写处置人' 'admin' $rv8[1]
    CheckEq '举报不成立写处置理由' $dismissReason $rv8[2]
    CheckTrue '举报不成立写处置时间' ("$($rv8[3])".Length -gt 0)
    CheckEq '举报不成立不改变物品在售状态(1)' 1 (Get-ItemStatus $dismissItemId)
    CheckEq '举报不成立不扣发布人信用分' ($studentCredit0 - 30) (Get-UserCredit $studentId)
    CheckEq '举报不成立不产生扣分流水' 0 ([int](SqlValue "SELECT COUNT(*) FROM t_credit_log WHERE user_id=$studentId AND biz_no='REPORT_$r8'"))
    $repLog8 = [int](SqlValue "SELECT COUNT(*) FROM t_oper_log WHERE oper_type='REPORT_HANDLE' AND oper_desc LIKE '%举报#$r8%' AND oper_desc LIKE '%$dismissReason%'")
    CheckEq '举报不成立可查举报处置流水' 1 $repLog8
    $msg8 = SqlValue "SELECT content FROM t_message WHERE user_id=$reporterId AND biz_no='REPORT_$r8' ORDER BY id DESC LIMIT 1"
    CheckTrue '举报不成立通知举报人且含编号与理由' ("$msg8" -like '*不成立*' -and "$msg8" -like "*$dismissReason*" -and "$msg8" -like "*$r8*") "msg=[$msg8]"
    CheckEq '举报不成立不影响管理员信用分' $adminCredit0 (Get-UserCredit $adminId)

    Write-Host "`n-- 5. 待审列表数据实时性：信用分与历史违规次数随信用流水更新 --"
    $listResp2 = Invoke-Json -Path '/admin/items' -Session $admin
    $listItems2 = @()
    if ($null -ne $listResp2 -and $null -ne $listResp2.data) { $listItems2 = @($listResp2.data.list) }
    $idxR0 = Get-ListIndex $listItems2 $refItemId
    CheckTrue '待审测试物品 R0 仍在首页' ($idxR0 -ge 0)
    if ($idxR0 -ge 0) {
        $vo2 = $listItems2[$idxR0]
        CheckEq '待审列表发布人信用分实时更新' (Get-UserCredit $studentId) $vo2.publisherCreditScore
        CheckEq '待审列表历史违规次数实时更新' (Get-ViolationCount $studentId) $vo2.violationCount
        CheckEq '历史违规次数已增加2次' ($studentViolation0 + 2) $vo2.violationCount
    }
    CheckEq '全部操作结束后管理员信用分仍不变' $adminCredit0 (Get-UserCredit $adminId)
}
finally {
    Write-Host "`n-- 清理验收数据（$marker） --" -ForegroundColor DarkGray
    try {
        $ids = @($script:CreatedItemIds | ForEach-Object { [int]$_ } | Sort-Object -Unique)
        $rids = @($script:CreatedReportIds | ForEach-Object { [int]$_ } | Sort-Object -Unique)
        if ($ids.Count -gt 0) {
            $csv = $ids -join ','
            SqlExec "DELETE FROM t_message WHERE biz_no IN ($(($ids | ForEach-Object { "'AUDIT_ITEM_$_'" }) -join ','))"
            $itemConds = ($ids | ForEach-Object { "oper_desc LIKE '%物品#$($_ + 0)%'" }) -join ' OR '
            SqlExec "DELETE FROM t_oper_log WHERE $itemConds"
            SqlExec "DELETE FROM t_item_image WHERE item_id IN ($csv)"
            SqlExec "DELETE FROM t_report WHERE target_id IN ($csv)"
            SqlExec "DELETE FROM t_item WHERE id IN ($csv)"
        }
        if ($rids.Count -gt 0) {
            SqlExec "DELETE FROM t_message WHERE user_id<>0 AND biz_no IN ($(($rids | ForEach-Object { "'REPORT_$_'" }) -join ','))"
            SqlExec "DELETE FROM t_credit_log WHERE user_id=$studentId AND biz_no IN ($(($rids | ForEach-Object { "'REPORT_$_'" }) -join ','))"
            $ridConds = ($rids | ForEach-Object { "oper_desc LIKE '%举报#$($_ + 0)%'" }) -join ' OR '
            SqlExec "DELETE FROM t_oper_log WHERE $ridConds"
            SqlExec "DELETE FROM t_report WHERE id IN ($($rids -join ','))"
        }
        SqlExec "UPDATE t_user SET credit_score=$studentCredit0 WHERE id=$studentId"
        if ($adminId -gt 0) { SqlExec "UPDATE t_user SET credit_score=$adminCredit0 WHERE id=$adminId" }
        Write-Host '  已清理测试物品/图片/举报/流水/消息，并恢复测试用户信用分。' -ForegroundColor DarkGray
    } catch {
        Write-Host "  清理失败，请手工核对 marker=$marker ：$($_.Exception.Message)" -ForegroundColor Yellow
    }
}

Write-Host "`n== 验收结果：通过 $script:Pass 项，失败 $script:Fail 项 ==" -ForegroundColor Cyan
if ($script:Fail -gt 0) { exit 1 }
exit 0
