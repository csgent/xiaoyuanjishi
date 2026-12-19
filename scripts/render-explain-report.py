"""Render the captured MySQL EXPLAIN outputs as review-friendly HTML pages.

The input files are the unedited `mysql --table -e "EXPLAIN ..."` outputs saved
under docs/perf/raw. The HTML only selects key columns for readability; the raw
full-width tables remain in that directory.
"""
from pathlib import Path
from html import escape
import json


ROOT = Path(__file__).resolve().parents[1]
PERF = ROOT / "docs" / "perf"
RAW = PERF / "raw"


def parse_mysql_table(path: Path) -> tuple[list[str], list[dict[str, str]]]:
    lines = [line.strip() for line in path.read_text(encoding="utf-8").splitlines() if line.strip().startswith("|")]
    header = [cell.strip() for cell in lines[0].strip("|").split("|")]
    rows = []
    for line in lines[2:]:
        cells = [cell.strip() for cell in line.strip("|").split("|")]
        rows.append(dict(zip(header, cells)))
    return header, rows


def table_html(raw_name: str, columns: list[str]) -> str:
    _, rows = parse_mysql_table(RAW / raw_name)
    head = "".join(f"<th>{escape(column)}</th>" for column in columns)
    body = []
    for row in rows:
        key_used = row.get("key", "NULL") not in ("", "NULL")
        extra = row.get("Extra", "")
        try:
            estimated_rows = int(row.get("rows", "0"))
        except ValueError:
            estimated_rows = 0
        warn = "filesort" in extra and estimated_rows > 100
        classes = "hit" if key_used else ""
        if warn:
            classes += " warn"
        cells = []
        for column in columns:
            value = row.get(column, "")
            if column == "key" and value not in ("", "NULL"):
                value = f"<span class=\"key\">{escape(value)}</span>"
            else:
                value = escape(value)
            cells.append(f"<td>{value}</td>")
        body.append(f"<tr class=\"{classes.strip()}\">{''.join(cells)}</tr>")
    return (
        "<div class=\"table-wrap\"><table>"
        f"<thead><tr>{head}</tr></thead><tbody>{''.join(body)}</tbody></table></div>"
    )


def case_html(index: str, title: str, meta: str, plan: str, note: str, warn: bool = False) -> str:
    return f"""
    <section class="case">
      <div class="case-head">
        <div class="case-index">{escape(index)}</div>
        <div>
          <h2>{escape(title)}</h2>
          <div class="case-meta">{meta}</div>
        </div>
        <button class="pill{' warn-pill' if warn else ''}">{'索引过滤 + 排序' if warn else '走索引'}</button>
      </div>
      {plan}
      <div class="note">{note}</div>
    </section>"""


def page(title: str, eyebrow: str, lead: str, metrics: list[tuple[str, str, str]], cases: str, footer: str) -> str:
    metric_html = "".join(
        f'<div class="metric {tone}"><div class="metric-value">{escape(value)}</div><div class="metric-label">{escape(label)}</div></div>'
        for value, label, tone in metrics
    )
    return f"""<!doctype html>
<html lang="zh-CN">
<head>
<meta charset="utf-8">
<title>{escape(title)}</title>
<style>
*{{box-sizing:border-box}}
body{{margin:0;background:#edf2f8;color:#182230;font-family:"Microsoft YaHei","Segoe UI",Arial,sans-serif}}
.sheet{{width:1540px;margin:26px auto;background:#fff;border-radius:24px;padding:46px 52px 40px;box-shadow:0 16px 46px rgba(15,35,70,.12)}}
.top{{display:flex;align-items:center;justify-content:space-between;margin-bottom:18px}}
.eyebrow{{color:#2563eb;font-weight:700;letter-spacing:1.7px;font-size:15px}}
.env{{color:#64748b;font-size:14px;background:#f1f5f9;border-radius:999px;padding:8px 15px}}
h1{{font-size:44px;line-height:1.2;margin:0 0 12px;letter-spacing:-.5px}}
.lead{{margin:0;color:#475569;font-size:19px;line-height:1.65}}
.metrics{{display:grid;grid-template-columns:repeat(4,1fr);gap:14px;margin:27px 0 28px}}
.metric{{border:1px solid #dbe4ef;border-radius:15px;padding:16px 19px;background:#f8fafc}}
.metric.good{{background:#ecfdf5;border-color:#bbf7d0}}
.metric.blue{{background:#eff6ff;border-color:#bfdbfe}}
.metric-value{{font-size:31px;font-weight:750;line-height:1.25;color:#0f172a}}
.metric-label{{font-size:14px;color:#64748b;margin-top:7px}}
.section-label{{font-size:15px;font-weight:700;color:#334155;margin:0 0 11px;display:flex;justify-content:space-between}}
.section-label span{{font-weight:400;color:#64748b}}
.case{{border:1px solid #dbe4ef;border-radius:17px;margin-top:16px;overflow:hidden;background:#fff}}
.case-head{{display:flex;gap:14px;align-items:flex-start;padding:18px 22px 14px}}
.case-index{{background:#dbeafe;color:#1d4ed8;font-weight:750;font-size:16px;border-radius:10px;padding:7px 11px;line-height:1}}
h2{{font-size:22px;margin:0 0 6px;line-height:1.35}}
.case-meta{{font-size:14px;color:#64748b;line-height:1.55}}
.pill{{margin-left:auto;border:0;border-radius:999px;background:#dcfce7;color:#166534;font-weight:700;font-size:14px;padding:9px 15px;white-space:nowrap}}
.pill.warn-pill{{background:#fef3c7;color:#92400e}}
.table-wrap{{margin:0 22px;border:1px solid #e2e8f0;border-radius:11px;overflow:hidden}}
table{{width:100%;border-collapse:collapse;font-size:14px;font-family:Consolas,"Microsoft YaHei",monospace}}
th{{background:#f1f5f9;color:#475569;text-align:left;font-weight:700;padding:10px 10px;white-space:nowrap}}
td{{padding:10px 10px;border-top:1px solid #e8eef5;white-space:nowrap;vertical-align:middle}}
tbody tr.hit td{{background:#f0fdf4}}
tbody tr.warn td{{background:#fffbeb}}
.key{{background:#dcfce7;color:#166534;border-radius:6px;padding:3px 7px;font-weight:700}}
tr.warn .key{{background:#fef3c7;color:#92400e}}
.note{{margin:13px 22px 19px;padding:11px 15px;background:#f8fafc;border-left:4px solid #60a5fa;border-radius:0 8px 8px 0;color:#475569;font-size:14.5px;line-height:1.65}}
.note b{{color:#1e3a8a}}
.note code{{background:#e2e8f0;color:#0f172a;padding:2px 6px;border-radius:4px}}
.legend{{display:flex;gap:18px;align-items:center;color:#64748b;font-size:13.5px;margin:18px 2px 0}}
.legend i{{display:inline-block;width:10px;height:10px;border-radius:3px;margin-right:6px}}
.legend .green{{background:#86efac}} .legend .amber{{background:#fcd34d}}
.footer{{margin-top:24px;padding-top:17px;border-top:1px solid #e2e8f0;color:#64748b;font-size:13px;line-height:1.65}}
.footer code{{color:#334155}}
</style>
</head>
<body>
<main class="sheet">
  <div class="top"><div class="eyebrow">{escape(eyebrow)}</div><div class="env">MySQL 5.7.30 · 127.0.0.1 · 2026-12-19</div></div>
  <h1>{escape(title)}</h1>
  <p class="lead">{lead}</p>
  <div class="metrics">{metric_html}</div>
  <div class="section-label">MySQL EXPLAIN 关键列 <span>绿色 = 使用索引；黄色 = 仍有 filesort 的索引过滤路径</span></div>
  {cases}
  <div class="legend"><span><i class="green"></i>key 非 NULL，走索引</span><span><i class="amber"></i>候选集仍需排序，但已用索引过滤</span><span>为便于阅读省略 possible_keys / partitions / filtered，完整表格见 raw/</span></div>
  <div class="footer">{footer}</div>
</main>
</body>
</html>"""


def main() -> None:
    benchmark = json.loads((PERF / "benchmark-results.json").read_text(encoding="utf-8"))
    by_case = {row["case"]: row for row in benchmark["results"]}
    overall_max = max(row["maxMs"] for row in benchmark["results"])
    list_cols = ["id", "select_type", "table", "type", "key", "key_len", "ref", "rows", "Extra"]
    detail_cols = ["id", "table", "type", "key", "key_len", "ref", "rows", "Extra"]

    list_cases = case_html(
        "01", "默认排序 · created_at desc",
        "<code>ORDER BY i.created_at DESC, i.id DESC LIMIT 0, 12</code>",
        table_html("explain-list-default.txt", list_cols),
        "<b>DERIVED i</b> 在 80,015 条在售记录上走 <code>idx_status_deleted_created</code>（range，扫描 49,414 行估算），直接产出排序后的 12 行；外层只对这 12 行回表并组装卖家、分类。"
    )
    list_cases += case_html(
        "02", "价格升序 · price asc",
        "<code>ORDER BY i.price ASC, i.id ASC LIMIT 0, 12</code>",
        table_html("explain-list-price.txt", list_cols),
        "<b>DERIVED i</b> 走 <code>idx_status_deleted_price</code>（ref，key_len=2）；同价时用主键 id 升序作为稳定次序。外层同样只处理 12 行。"
    )
    list_cases += case_html(
        "03", "卖家信用降序 · credit desc",
        "<code>ORDER BY su.credit_score DESC, i.created_at DESC, i.id DESC LIMIT 0, 12</code>",
        table_html("explain-list-credit.txt", list_cols),
        "<b>DERIVED i</b> 先用 <code>idx_status_category_created</code> 过滤在售集，再连接 4 行卖家表按信用分 filesort。信用分位于 t_user，不属于 t_item 索引；该场景 5 轮最大耗时 " + f"<b>{by_case['credit-sort']['maxMs']} ms</b>，仍满足 ≤300 ms。",
        warn=True,
    )
    list_metrics = [
        ("100,029", "t_item 总记录数", ""),
        ("80,015", "status=1 在售记录数", "blue"),
        (f"{overall_max} ms", "14 个场景 × 5 轮中的最大 HTTP 耗时", "good"),
        (f"{by_case['default']['maxMs']} ms", "默认排序 5 轮最大耗时", "good"),
    ]
    (PERF / "explain-list-100k.html").write_text(
        page(
            "10 万条物品 · 列表查询执行计划",
            "CAMPUS LOOP · API-31 性能验收证据",
            "100,000 条性能样本已写入本机 MySQL；以下计划由最终 MyBatis SQL 的等价语句实际执行 EXPLAIN 得到。列表用两阶段查询，先按白名单索引排序取 12 个 id，再回表组装。",
            list_metrics,
            list_cases,
            "证据来源：<code>mysql --table -e \"EXPLAIN ...\"</code>，原始输出与完整 SQL 位于 <code>docs/perf/raw/</code>；HTTP 耗时为 2026-12-19 本机回环实测，每场景预热 1 次、记录 5 次，详见 <code>docs/perf/benchmark-results.json</code>。这是本机验收数据，不等同于生产 SLA。",
        ),
        encoding="utf-8",
    )

    detail_cases = case_html(
        "01", "物品 + 分类 + 卖家信用（一次取回）",
        "第 1 次查询 · <code>ItemMapper.selectDetailById(23)</code>，同时计算信用等级标签",
        table_html("explain-detail.txt", detail_cols),
        "主键 <code>PRIMARY</code> 点查 t_item（type=const）；分类、卖家分别按主键 const 关联，共返回 1 条；卖家信用分 100，映射为「优秀」。"
    )
    detail_cases += case_html(
        "02", "同类在售推荐 · 最多 4 条",
        "第 2 次查询 · <code>ItemMapper.selectRecommendations(category_id=3, id&lt;&gt;23)</code>",
        table_html("explain-detail-recommendations.txt", detail_cols),
        "t_item 走 <code>idx_status_category_created</code>（ref，key_len=5，const,const），先过滤同分类、在售、未删除，再按创建时间取 4 条并排除当前物品；实际返回 id 32、92、152、212。"
    )
    detail_cases += case_html(
        "03", "当前物品 + 推荐物品图片 · 批量取回",
        "第 3 次查询 · <code>ItemImageMapper.selectByItemIds([23,32,92,152,212])</code>",
        table_html("explain-detail-images.txt", detail_cols),
        "<code>FORCE INDEX (idx_item_sort)</code> 让 4 行的小表也稳定走 <code>idx_item_sort</code>（range，key_len=4），按 item_id / sort_no 批量读取；当前物品 23 返回 2 张图，并为首条图片生成 coverUrl、为 4 条推荐各取首图。"
    )
    detail_metrics = [
        ("3 次", "详情聚合固定查询次数", "blue"),
        ("1 条", "物品、分类、卖家一次取回", ""),
        ("4 条", "同类在售推荐上限", ""),
        ("PRIMARY", "主查询 type = const", "good"),
    ]
    (PERF / "explain-detail-three-queries.html").write_text(
        page(
            "物品详情 · 三次索引查询",
            "CAMPUS LOOP · API-33 详情查询证据",
            "GET /api/items/23 的在售物品聚合：第 1 次取物品、分类、卖家信用，第 2 次取同类在售推荐 4 条，第 3 次按 id 批量取当前物品与推荐的图片；不在 Service 循环中发 SQL。",
            detail_metrics,
            detail_cases,
            "证据来源：<code>mysql --table -e \"EXPLAIN ...\"</code>，原始输出与完整 SQL 位于 <code>docs/perf/raw/</code>。图片查询使用 <code>FORCE INDEX (idx_item_sort)</code> 的原因是小结果集时优化器可能选择全表扫描，强制索引使验收计划稳定；索引本身已在 <code>sql/schema.sql</code> 定义。",
        ),
        encoding="utf-8",
    )
    print("Rendered explain-list-100k.html and explain-detail-three-queries.html")


if __name__ == "__main__":
    main()
