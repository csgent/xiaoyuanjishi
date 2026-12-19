#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""Activity API-48/49/50 HTTP + MySQL + Redis acceptance.

Checks:
  1. 150 quota, 160 distinct users concurrently joining -> exactly 150 succeed;
     joined == 150, join rows == 150, Redis quota key == 0.
  2. Duplicate join returns 90001 (not 70001) and consumes no extra quota.
  3. List/detail fields, remaining count, item stream activity markers.
  4. Unlimited quota=0 succeeds without Redis key and increments joined.
  5. 20 concurrent requests from one user -> one row and one slot consumed;
     duplicate-key conflicts return 90001, temporary quota reservations are
     restored, and a later duplicate request also returns 90001.
  6. With Redis stopped, 40 users race for 20 slots -> exactly 20 succeed by
     conditional DB UPDATE; duplicate still returns 90001 and does not increment.

Usage:
  python scripts/acceptance_activity.py --manage-redis
  python scripts/acceptance_activity.py --keep --base-url http://127.0.0.1:8080/loop

--manage-redis is required for phase 6 because it executes Redis SHUTDOWN NOSAVE.
Test rows use an ACT-ACCEPT-<runid> marker and are deleted in finally unless --keep.
"""
import argparse
import concurrent.futures
import json
import os
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MYSQL = ROOT / "mysql57" / "bin" / "mysql.exe"
TOOLS = Path.home() / ".dsh-tools"
REDIS_DIR = TOOLS / "redis-5.0.14.1"
REDIS_CLI = REDIS_DIR / "redis-cli.exe"
REDIS_SERVER = REDIS_DIR / "redis-server.exe"


def run_mysql(sql):
    cmd = [
        str(MYSQL), "--host=127.0.0.1", "--port=3306", "--user=root",
        "--password=root", "--default-character-set=utf8mb4", "-N", "-B",
        "campus_loop",
    ]
    result = subprocess.run(cmd, input=sql.encode("utf-8"), stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, timeout=60)
    if result.returncode != 0:
        raise RuntimeError("mysql failed: " + result.stderr.decode("utf-8", "replace"))
    return result.stdout.decode("utf-8", "replace").strip()


def redis_cli(*args, quiet=False):
    result = subprocess.run(
        [str(REDIS_CLI), "-h", "127.0.0.1", "-p", "6379", *args],
        stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=10, text=True,
        encoding="utf-8", errors="replace",
    )
    if not quiet and result.returncode != 0:
        raise RuntimeError("redis-cli failed: " + (result.stderr or result.stdout))
    return result.stdout.strip()


def redis_up():
    try:
        return "PONG" in redis_cli("ping", quiet=True)
    except Exception:
        return False


def wait_redis(up, timeout=15):
    deadline = time.time() + timeout
    while time.time() < deadline:
        if redis_up() == up:
            return
        time.sleep(0.2)
    raise AssertionError("Redis did not become %s" % ("up" if up else "down"))


def start_redis():
    if redis_up():
        return None
    creationflags = getattr(subprocess, "CREATE_NO_WINDOW", 0)
    proc = subprocess.Popen(
        [str(REDIS_SERVER), "redis.windows.conf"], cwd=str(REDIS_DIR),
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
        creationflags=creationflags,
    )
    wait_redis(True)
    return proc


def stop_redis():
    redis_cli("shutdown", "nosave", quiet=True)
    time.sleep(0.3)
    wait_redis(False)


class Client:
    def __init__(self, base_url):
        self.base_url = base_url.rstrip("/")
        self.opener = urllib.request.build_opener(
            urllib.request.HTTPCookieProcessor())

    def call(self, method, path, body=None, timeout=90):
        data = None
        headers = {}
        if body is not None:
            data = json.dumps(body).encode("utf-8")
            headers["Content-Type"] = "application/json; charset=utf-8"
        req = urllib.request.Request(self.base_url + path, data=data, method=method,
                                     headers=headers)
        try:
            with self.opener.open(req, timeout=timeout) as response:
                raw = response.read().decode("utf-8", "replace")
                status = response.status
        except urllib.error.HTTPError as exc:
            raw = exc.read().decode("utf-8", "replace")
            status = exc.code
        except Exception as exc:
            return {"code": -1, "message": str(exc), "_status": -1}
        try:
            parsed = json.loads(raw)
        except Exception:
            parsed = {"code": -1, "message": raw[:300]}
        parsed["_status"] = status
        return parsed

    def login(self, account):
        response = self.call("POST", "/api/auth/login",
                             {"account": account, "password": "123456"}, 30)
        assert response.get("code") == 0, "login %s failed: %s" % (account, response)
        return response


def result_summary(results):
    counts = {}
    for item in results:
        key = "%s|%s" % (item.get("code"), item.get("message"))
        counts[key] = counts.get(key, 0) + 1
    return counts


def concurrent_join(clients, activity_id, start_delay=0.5):
    start = threading.Event()

    def worker(client):
        start.wait(15)
        return client.call("POST", "/api/activities/%s/join" % activity_id)

    with concurrent.futures.ThreadPoolExecutor(max_workers=len(clients)) as pool:
        futures = [pool.submit(worker, c) for c in clients]
        time.sleep(start_delay)
        start.set()
        return [f.result(timeout=150) for f in futures]


def db_single(sql):
    output = run_mysql(sql).splitlines()
    return output[-1].strip() if output else ""


def check(condition, message):
    if not condition:
        raise AssertionError(message)
    print("PASS: " + message)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base-url", default="http://127.0.0.1:8080/loop")
    parser.add_argument("--keep", action="store_true", help="keep marker rows for inspection")
    parser.add_argument("--manage-redis", action="store_true",
                        help="allow stopping/restarting local Redis for the fallback phase")
    args = parser.parse_args()
    if not MYSQL.exists():
        raise SystemExit("mysql client not found: %s" % MYSQL)

    stamp = str(int(time.time()))
    prefix = "actacc_%s_" % stamp
    title_prefix = "ACT-ACCEPT-%s" % stamp
    activity_ids = []
    users = []
    started_redis = None
    redis_was_up = redis_up()

    try:
        print("== seeding 160 users / 4 activities (marker %s) ==" % title_prefix)
        rows = []
        for i in range(160):
            account = "%s%03d" % (prefix, i)
            rows.append("('%s','验收用户%03d',SHA2('123456',256),'student',1)" % (account, i))
        run_mysql(
            "INSERT INTO t_user(account,nickname,password,role,status) VALUES\n"
            + ",\n".join(rows) + ";\n"
        )
        users = run_mysql(
            "SELECT id FROM t_user WHERE account LIKE '%s%%' ORDER BY account;" % prefix
        ).splitlines()
        check(len(users) == 160, "seeded 160 distinct users")

        def create_activity(suffix, quota):
            sql = (
                "INSERT INTO t_activity(title,description,club_id,start_at,end_at,place,"
                "quota,joined,status) VALUES ('%s-%s','acceptance',3,"
                "DATE_SUB(NOW(),INTERVAL 1 MINUTE),DATE_ADD(NOW(),INTERVAL 1 DAY),"
                "'acceptance-place',%d,0,1);\n" % (title_prefix, suffix, quota)
            )
            run_mysql(sql)
            activity_id = int(db_single(
                "SELECT id FROM t_activity WHERE title='%s-%s' ORDER BY id DESC LIMIT 1;"
                % (title_prefix, suffix)))
            activity_ids.append(activity_id)
            return activity_id

        finite_id = create_activity("finite150", 150)
        fallback_id = create_activity("fallback20", 20)
        unlimited_id = create_activity("unlimited", 0)
        duplicate_id = create_activity("duplicate10", 10)

        print("== logging in 160 users ==")
        clients = [Client(args.base_url) for _ in users]
        for i, (client, account) in enumerate(zip(clients, ["%s%03d" % (prefix, j)
                                                            for j in range(160)])):
            client.login(account)

        print("== phase 1: 160 concurrent joins, quota 150, Redis up ==")
        if not redis_up():
            started_redis = start_redis()
        redis_cli("del", "loop:activity:quota:%d" % finite_id, quiet=True)
        results = concurrent_join(clients, finite_id)
        print("join result counts:", result_summary(results))
        success_count = sum(1 for r in results if r.get("code") == 0)
        full_count = sum(1 for r in results if r.get("code") == 90004)
        check(success_count == 150, "exactly 150/160 concurrent joins succeed")
        check(full_count == 10, "the other 10 receive ACTIVITY_FULL(90004)")
        joined_db = int(db_single(
            "SELECT joined FROM t_activity WHERE id=%d;" % finite_id))
        rows_db = int(db_single(
            "SELECT COUNT(*) FROM t_activity_join WHERE activity_id=%d;" % finite_id))
        check(joined_db == 150, "t_activity.joined == 150 (not oversold)")
        check(rows_db == 150, "t_activity_join rows == 150")
        check(redis_cli("get", "loop:activity:quota:%d" % finite_id) == "0",
              "Redis quota key is 0 after the race")
        successful_index = next(i for i, r in enumerate(results) if r.get("code") == 0)
        failed_index = next(i for i, r in enumerate(results) if r.get("code") == 90004)

        print("== phase 2: duplicate activity join error 90001 ==")
        duplicate = clients[successful_index].call(
            "POST", "/api/activities/%d/join" % finite_id)
        print("duplicate response:", {k: duplicate.get(k) for k in ("code", "message")})
        check(duplicate.get("code") == 90001, "duplicate returns ACTIVITY_ALREADY_JOINED 90001")
        check(duplicate.get("code") != 70001, "does not reuse REVIEW_DUPLICATE 70001")
        check("已报名该活动" == duplicate.get("message"), "duplicate message is 已报名该活动")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % finite_id)) == 150,
              "duplicate does not increase joined")
        check(int(db_single("SELECT COUNT(*) FROM t_activity_join WHERE activity_id=%d;"
                            % finite_id)) == 150, "duplicate leaves one row per user")

        print("== phase 2b: 20 concurrent joins from the same user ==")
        duplicate_clients = [Client(args.base_url) for _ in range(20)]
        duplicate_account = "%s%03d" % (prefix, 0)
        for duplicate_client in duplicate_clients:
            duplicate_client.login(duplicate_account)
        duplicate_results = concurrent_join(duplicate_clients, duplicate_id)
        print("same-user join counts:", result_summary(duplicate_results))
        check(sum(1 for r in duplicate_results if r.get("code") == 0) == 1,
              "only one of 20 same-user concurrent joins succeeds")
        check(all(r.get("code") in (0, 90001, 90004) for r in duplicate_results),
              "same-user losers receive duplicate or temporary full, not system errors")
        check(any(r.get("code") == 90001 for r in duplicate_results),
              "same-user concurrent duplicate-key conflict returns 90001")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % duplicate_id)) == 1,
              "same-user race consumes only one quota slot")
        check(int(db_single("SELECT COUNT(*) FROM t_activity_join WHERE activity_id=%d;"
                            % duplicate_id)) == 1, "same-user race writes only one join row")
        check(redis_cli("get", "loop:activity:quota:%d" % duplicate_id) == "9",
              "duplicate-key conflicts restore Redis quota to 9")
        later_duplicate = duplicate_clients[0].call(
            "POST", "/api/activities/%d/join" % duplicate_id)
        check(later_duplicate.get("code") == 90001,
              "later duplicate returns 90001 and consumes no slot")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % duplicate_id)) == 1,
              "same-user race joined stays 1 after later duplicate")

        print("== phase 3: list and detail ==")
        list_resp = clients[successful_index].call(
            "GET", "/api/activities?pageNum=1&pageSize=50&keyword="
            + urllib.parse.quote(title_prefix + "-finite150"))
        check(list_resp.get("code") == 0 and list_resp["data"]["total"] == 1,
              "activity list finds the finite activity")
        card = list_resp["data"]["list"][0]
        check(card["quota"] == 150 and card["joined"] == 150 and card["remaining"] == 0,
              "list returns quota=150, joined=150, remaining=0")
        detail = clients[successful_index].call("GET", "/api/activities/%d" % finite_id)
        check(detail.get("code") == 0, "detail returns code 0")
        data = detail["data"]
        check(data["hasJoined"] is True and data["remaining"] == 0,
              "joined user detail hasJoined=true, remaining=0")
        check(isinstance(data.get("items"), list) and len(data["items"]) > 0,
              "detail contains a non-empty item stream")
        check(all(item.get("activityId") == finite_id
                  and item.get("activityTitle") == title_prefix + "-finite150"
                  for item in data["items"]),
              "every item carries activityId and activityTitle")
        other_detail = clients[failed_index].call("GET", "/api/activities/%d" % finite_id)
        check(other_detail["data"]["hasJoined"] is False,
              "full-but-not-joined user detail hasJoined=false")
        missing = clients[successful_index].call("GET", "/api/activities/2147483000")
        check(missing.get("code") == 90003, "unknown activity returns 90003")

        print("== phase 4: quota=0 unlimited activity ==")
        check(redis_cli("exists", "loop:activity:quota:%d" % unlimited_id) == "0",
              "unlimited activity has no quota key")
        unlimited_results = concurrent_join(clients[:5], unlimited_id)
        print("unlimited join counts:", result_summary(unlimited_results))
        check(all(r.get("code") == 0 for r in unlimited_results),
              "5 joins on quota=0 activity all succeed")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % unlimited_id)) == 5,
              "unlimited activity joined increments to 5")
        check(redis_cli("exists", "loop:activity:quota:%d" % unlimited_id) == "0",
              "unlimited activity still has no quota key")
        unlimited_card = clients[0].call(
            "GET", "/api/activities?pageNum=1&pageSize=50&keyword="
            + urllib.parse.quote(title_prefix + "-unlimited"))["data"]["list"][0]
        check(unlimited_card["quota"] == 0 and unlimited_card["unlimited"] is True
              and unlimited_card["remaining"] is None,
              "list marks unlimited=true and remaining=null for quota=0")

        print("== phase 5: Redis stopped, 40 users race for 20 DB slots ==")
        if not args.manage_redis:
            raise AssertionError("--manage-redis is required for phase 5")
        redis_cli("del", "loop:activity:quota:%d" % fallback_id, quiet=True)
        stop_redis()
        db_results = concurrent_join(clients[:40], fallback_id)
        print("fallback join counts:", result_summary(db_results))
        db_success = sum(1 for r in db_results if r.get("code") == 0)
        db_full = sum(1 for r in db_results if r.get("code") == 90004)
        check(db_success == 20, "exactly 20/40 succeed with Redis down")
        check(db_full == 20, "the other 20 receive ACTIVITY_FULL(90004)")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % fallback_id)) == 20,
              "DB fallback joined == quota == 20 (no oversell)")
        check(int(db_single("SELECT COUNT(*) FROM t_activity_join WHERE activity_id=%d;"
                            % fallback_id)) == 20, "DB fallback writes exactly 20 records")
        db_duplicate_index = next(i for i, r in enumerate(db_results) if r.get("code") == 0)
        db_duplicate = clients[db_duplicate_index].call(
            "POST", "/api/activities/%d/join" % fallback_id)
        check(db_duplicate.get("code") == 90001,
              "Redis-down duplicate returns 90001 and consumes no extra slot")
        check(int(db_single("SELECT joined FROM t_activity WHERE id=%d;" % fallback_id)) == 20,
              "joined remains 20 after Redis-down duplicate")
        restarted = start_redis()
        if started_redis is None:
            started_redis = restarted
        wait_redis(True)
        print("PASS: Redis restarted after fallback phase")
    finally:
        if not args.keep:
            try:
                if not redis_up():
                    started_redis = start_redis() or started_redis
                ids = run_mysql(
                    "SELECT id FROM t_activity WHERE title LIKE 'ACT-ACCEPT-%s%%';" % stamp
                ).splitlines()
                if ids:
                    id_list = ",".join(str(int(x)) for x in ids)
                    run_mysql("DELETE FROM t_activity_join WHERE activity_id IN (%s);" % id_list)
                    run_mysql("DELETE FROM t_activity WHERE id IN (%s);" % id_list)
                    redis_cli("del", *["loop:activity:quota:%s" % x for x in ids], quiet=True)
                run_mysql("DELETE FROM t_user WHERE account LIKE '%s%%';" % prefix)
                print("cleaned test rows for marker " + stamp)
            except Exception as cleanup_error:
                print("CLEANUP WARNING:", cleanup_error, file=sys.stderr)
        else:
            print("kept test rows for marker %s; activity ids=%s" % (stamp, activity_ids))
        if not redis_was_up and not args.keep and started_redis is not None:
            redis_cli("shutdown", "nosave", quiet=True)

    print("ACCEPTANCE PASSED")


if __name__ == "__main__":
    main()
