#!/usr/bin/env bash
# 捐赠模块 API-23~26 验收脚本
# 用法：在项目根目录执行 bash scripts/acceptance_donation.sh
set -u
BASE="http://127.0.0.1:8080/loop/api"
JS="/tmp/dj"
PDF="$JS/cred.pdf"
PASS=0; FAIL=0

ok()  { PASS=$((PASS+1)); echo "  OK   $1"; }
bad() { FAIL=$((FAIL+1)); echo "  FAIL $1 :: $2"; }
check() { # name expected actual
  if [ "$2" = "$3" ]; then ok "$1"; else bad "$1" "expected=[$2] actual=[$3]"; fi
}
contains() { # name haystack needle
  if echo "$2" | grep -q -- "$3"; then ok "$1"; else bad "$1" "not found [$3] in: $(echo "$2" | cut -c1-200)"; fi
}
not_contains() { # name haystack needle
  if echo "$2" | grep -q -- "$3"; then bad "$1" "unexpected [$3] in: $(echo "$2" | cut -c1-200)"; else ok "$1"; fi
}
sql() { ./mysql57/bin/mysql.exe -uroot -proot campus_loop -N -B -e "$1" 2>/dev/null; }
jcode()  { echo "$1" | sed -n 's/.*"code":\(-\{0,1\}[0-9]*\).*/\1/p' | head -1; }
jid()    { echo "$1" | sed -n 's/.*"data":{"id":\([0-9]*\).*/\1/p' | head -1; }
jnum()   { echo "$2" | sed -n "s/.*\"$1\":\(-\{0,1\}[0-9]*\).*/\1/p" | head -1; }
jstr()   { echo "$2" | sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p" | head -1; }

login() { # account jar
  curl -s -c "$2" -H 'Content-Type: application/json' \
    -d "{\"account\":\"$1\",\"password\":\"123456\"}" "$BASE/auth/login" > "$2.login.json"
  check "登录 $1" "0" "$(jcode "$(cat "$2.login.json")")"
}
post() { curl -s -b "$1" -H 'Content-Type: application/json' -d "$3" "$BASE$2"; }
get()  { curl -s -b "$1" "$BASE$2"; }

cleanup() {
  sql "DELETE FROM t_donation WHERE item_id IN (SELECT id FROM t_item WHERE title LIKE '[验收]捐赠%');"
  sql "DELETE FROM t_message WHERE template_code='DONATION_RESULT' AND user_id IN (2,3,4);"
  sql "DELETE FROM t_item WHERE title LIKE '[验收]捐赠%';"
}

echo "== 准备数据 =="
mkdir -p "$JS"; rm -f "$JS"/*.jar "$JS"/*.json "$PDF"
cleanup
sql "INSERT INTO t_item (owner_id,title,category_id,condition_level,trade_mode,price,campus,status,is_deleted) VALUES
 (2,'[验收]捐赠A',1,'9','exchange',0.00,'本部',1,0),
 (2,'[验收]捐赠B',1,'9','exchange',0.00,'本部',1,0),
 (2,'[验收]捐赠F',1,'9','exchange',0.00,'本部',1,0),
 (2,'[验收]捐赠E-已下架',1,'9','exchange',0.00,'本部',3,0),
 (1,'[验收]捐赠D-他人物品',1,'9','exchange',0.00,'本部',1,0);"
IDA=$(sql "SELECT id FROM t_item WHERE title='[验收]捐赠A';")
IDB=$(sql "SELECT id FROM t_item WHERE title='[验收]捐赠B';")
IDF=$(sql "SELECT id FROM t_item WHERE title='[验收]捐赠F';")
IDD=$(sql "SELECT id FROM t_item WHERE title='[验收]捐赠D-他人物品';")
IDE=$(sql "SELECT id FROM t_item WHERE title='[验收]捐赠E-已下架';")
echo "  items: A=$IDA B=$IDB F=$IDF D=$IDD E=$IDE"
login student01 "$JS/s.jar"
login club01    "$JS/c1.jar"
login club02    "$JS/c2.jar"

echo "== C1 学生提交捐赠申请（API-23）=="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDA,\"clubId\":3}")
check "C1 code" "0" "$(jcode "$R")"
DID=$(jid "$R")
check "C1 返回 id 非空" "yes" "$([ -n "$DID" ] && echo yes || echo no)"
check "C1 status=0" "0" "$(jnum status "$R")"
check "C1 DB donation status=0" "0" "$(sql "SELECT status FROM t_donation WHERE id=$DID;")"
check "C1 物品锁定 status=2" "2" "$(sql "SELECT status FROM t_item WHERE id=$IDA;")"

echo "== C2 捐赠他人物品被拒 =="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDD,\"clubId\":3}")
check "C2 code=10002" "10002" "$(jcode "$R")"

echo "== C3 捐赠非在售物品被拒 =="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDE,\"clubId\":3}")
check "C3 code=30002" "30002" "$(jcode "$R")"

echo "== C3b 重复申请同一物品（已锁定）被拒 =="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDA,\"clubId\":3}")
check "C3b code=30003" "30003" "$(jcode "$R")"
check "C3b 未产生第二条记录" "1" "$(sql "SELECT COUNT(*) FROM t_donation WHERE item_id=$IDA;")"

echo "== C4 本社团待审列表（API-24）=="
R=$(get "$JS/c1.jar" "/donations/pending")
check "C4 club01 code" "0" "$(jcode "$R")"
contains "C4 club01 列表含 idA" "$R" "\"itemId\":$IDA"
R=$(get "$JS/c2.jar" "/donations/pending")
check "C4 club02 code" "0" "$(jcode "$R")"
not_contains "C4 club02 列表不含 club01 的申请" "$R" "\"itemId\":$IDA"

echo "== C5 学生访问待审列表被拒 =="
R=$(get "$JS/s.jar" "/donations/pending")
check "C5 code=10002" "10002" "$(jcode "$R")"

echo "== C6 社团B审核社团A的申请（60002）=="
R=$(post "$JS/c2.jar" "/donations/$DID/review" '{"approved":true,"purpose":"越权测试"}')
check "C6 code=60002" "60002" "$(jcode "$R")"
check "C6 DB 状态仍为 0" "0" "$(sql "SELECT status FROM t_donation WHERE id=$DID;")"

echo "== C7 社团A通过审核（API-25）=="
R=$(post "$JS/c1.jar" "/donations/$DID/review" '{"approved":true,"purpose":"用于冬季爱心义卖"}')
check "C7 code" "0" "$(jcode "$R")"
CRED=$(jstr credentialNo "$R")
echo "  credentialNo=$CRED"
check "C7 凭证号格式 CSU+yyyyMM+6位" "yes" "$(echo "$CRED" | grep -Eq '^CSU[0-9]{12}$' && echo yes || echo no)"
check "C7 DB status=1" "1" "$(sql "SELECT status FROM t_donation WHERE id=$DID;")"
check "C7 DB purpose 写入" "用于冬季爱心义卖" "$(sql "SELECT purpose FROM t_donation WHERE id=$DID;")"
check "C7 DB credential_no" "$CRED" "$(sql "SELECT credential_no FROM t_donation WHERE id=$DID;")"
MSG=$(sql "SELECT content FROM t_message WHERE template_code='DONATION_RESULT' AND user_id=2 ORDER BY id DESC LIMIT 1;")
contains "C7 捐赠人收到通知" "$MSG" "通过"
contains "C7 通知含凭证号" "$MSG" "$CRED"

echo "== C8 重复审核（40002，凭证号不变）=="
R=$(post "$JS/c1.jar" "/donations/$DID/review" '{"approved":true,"purpose":"重复审核"}')
check "C8 code=40002" "40002" "$(jcode "$R")"
check "C8 凭证号未变" "$CRED" "$(sql "SELECT credential_no FROM t_donation WHERE id=$DID;")"
check "C8 purpose 未被改写" "用于冬季爱心义卖" "$(sql "SELECT purpose FROM t_donation WHERE id=$DID;")"
check "C8 无第二个凭证号" "1" "$(sql "SELECT COUNT(*) FROM t_donation WHERE credential_no LIKE 'CSU%';")"

echo "== C9 驳回路径：状态2+驳回原因+物品解锁 =="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDB,\"clubId\":3}")
DIDB=$(jid "$R")
check "C9 申请 code" "0" "$(jcode "$R")"
R=$(post "$JS/c1.jar" "/donations/$DIDB/review" '{"status":2,"rejectReason":"物品成色不符合接收要求"}')
check "C9 驳回 code" "0" "$(jcode "$R")"
check "C9 DB status=2" "2" "$(sql "SELECT status FROM t_donation WHERE id=$DIDB;")"
check "C9 DB reject_reason" "物品成色不符合接收要求" "$(sql "SELECT reject_reason FROM t_donation WHERE id=$DIDB;")"
check "C9 物品解锁回 1" "1" "$(sql "SELECT status FROM t_item WHERE id=$IDB;")"
MSG=$(sql "SELECT content FROM t_message WHERE template_code='DONATION_RESULT' AND user_id=2 AND biz_no='D$DIDB';")
contains "C9 驳回通知" "$MSG" "驳回"

echo "== C10 club02 审核发给自己的申请（数据权限正向）=="
R=$(post "$JS/s.jar" "/donations" "{\"itemId\":$IDF,\"clubId\":4}")
DIDF=$(jid "$R")
check "C10 申请 code" "0" "$(jcode "$R")"
R=$(post "$JS/c2.jar" "/donations/$DIDF/review" '{"approved":true,"purpose":"环保回收再利用"}')
check "C10 club02 审核 code" "0" "$(jcode "$R")"
CREDF=$(jstr credentialNo "$R")
check "C10 凭证号格式" "yes" "$(echo "$CREDF" | grep -Eq '^CSU[0-9]{12}$' && echo yes || echo no)"
check "C10 两凭证号不同" "yes" "$([ "$CRED" != "$CREDF" ] && echo yes || echo no)"

echo "== C11 凭证查询（API-26，学号脱敏）=="
R=$(get "$JS/s.jar" "/donations/credential/$CRED")
check "C11 code" "0" "$(jcode "$R")"
contains "C11 含脱敏学号 2023**01" "$R" '2023\*\*01'
not_contains "C11 不含完整学号" "$R" '20230001'
contains "C11 含凭证号" "$R" "$CRED"
contains "C11 含用途" "$R" "用于冬季爱心义卖"

echo "== C12 凭证 PDF 下载 =="
META=$(curl -s -b "$JS/s.jar" -o "$PDF" -w '%{http_code} %{content_type}' "$BASE/donations/credential/$CRED/pdf")
check "C12 HTTP 200 + application/pdf" "yes" "$(echo "$META" | grep -q '^200 application/pdf' && echo yes || echo no)"
check "C12 文件头 %PDF" "%PDF" "$(head -c 4 "$PDF")"
SIZE=$(stat -c %s "$PDF" 2>/dev/null || wc -c < "$PDF")
check "C12 大小>5000B" "yes" "$([ "$SIZE" -gt 5000 ] && echo yes || echo no)"
echo "  pdf size=$SIZE"
check "C12 字体子集嵌入(FontFile2)" "yes" "$(grep -ac FontFile2 "$PDF" | awk '{print ($1>0)?"yes":"no"}')"

echo "== C13 未登录访问凭证 =="
R=$(curl -s "$BASE/donations/credential/$CRED")
check "C13 code=10001" "10001" "$(jcode "$R")"

echo "== C14 不存在的凭证号 =="
R=$(get "$JS/s.jar" "/donations/credential/CSU209912999999")
check "C14 code=60003" "60003" "$(jcode "$R")"

echo "== C15 PDF 二维码可解码（python）=="
if command -v python >/dev/null 2>&1; then PY=python; else PY=python3; fi
PDF_WIN=$(cygpath -m "$PDF")
QROUT=$($PY - <<PYEOF
import sys
try:
    import fitz, cv2, numpy as np
except ImportError as e:
    print("SKIP 依赖缺失:", e); sys.exit(2)
doc = fitz.open(r"$PDF_WIN")
page = doc[0]
found = False
for zoom in (2, 3, 4):
    pix = page.get_pixmap(matrix=fitz.Matrix(zoom, zoom))
    img = np.frombuffer(pix.samples, dtype=np.uint8).reshape(pix.height, pix.width, pix.n)
    gray = cv2.cvtColor(img, cv2.COLOR_RGB2GRAY) if pix.n >= 3 else img[:, :, 0]
    det = cv2.QRCodeDetector()
    data, _, _ = det.detectAndDecode(gray)
    if data:
        print("QR=" + data); found = True; break
sys.exit(0 if found else 3)
PYEOF
)
RC=$?
QRVAL=$(echo "$QROUT" | sed -n 's/^QR=\(.*\)$/\1/p' | head -1)
if [ $RC -eq 0 ]; then
  check "C15 二维码内容=凭证号" "$CRED" "$QRVAL"
elif [ $RC -eq 2 ]; then bad "C15 二维码解码" "python 依赖缺失（pymupdf/opencv），需手动验证: $QROUT"
else bad "C15 二维码解码" "未能从 PDF 解出二维码 rc=$RC out=$QROUT"; fi

echo "== 清理 =="
cleanup
check "清理后 t_donation 为空" "0" "$(sql "SELECT COUNT(*) FROM t_donation;")"

echo
echo "=============================="
echo "PASS=$PASS FAIL=$FAIL"
[ $FAIL -eq 0 ] && echo "验收通过" || echo "验收未通过"
exit $([ $FAIL -eq 0 ] && echo 0 || echo 1)
