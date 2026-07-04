#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
性能测试数据生成脚本
向 t_gateway_transaction 表插入约 300 万条模拟交易数据。
- 100 个接口（10 类 x 10 个）
- 每接口约 30,000 条
- 批量 INSERT（每批 500 条），分阶段暂停防止 MySQL 崩溃
"""

import json
import random
import uuid
import time
from datetime import datetime, timedelta

try:
    import pymysql
except ImportError:
    print("请先安装 pymysql: pip3 install pymysql")
    exit(1)

# ── 数据库连接配置 ──────────────────────────────────────────────
DB_CONFIG = {
    "host": "127.0.0.1",
    "port": 3306,
    "user": "root",
    "password": "mandy",
    "database": "mandydb",
    "charset": "utf8mb4",
    "connect_timeout": 600,
    "read_timeout": 600,
    "write_timeout": 600,
}

RECORDS_PER_API = 30_000
BATCH_SIZE = 500
BASE_DATE = datetime(2026, 6, 28, 0, 0, 0)
TOTAL_TARGET = 3_000_000
PAUSE_EVERY_N_APIS = 10     # 每处理 N 个接口暂停一次
PAUSE_DURATION = 5           # 暂停秒数

# ── 接口定义（10 类 x 10 个 = 100 个） ─────────────────────────
API_GROUPS = {
    "ORDER_SYS": ["order.query", "order.detail", "order.list", "order.create", "order.cancel",
                  "order.refund", "order.pay", "order.ship", "order.track", "order.evaluate"],
    "PRODUCT_SYS": ["product.list", "product.detail", "product.search", "product.category",
                    "product.stock", "product.price", "product.review", "product.recommend",
                    "product.compare", "product.promotion"],
    "USER_SYS": ["user.info", "user.profile", "user.address", "user.order", "user.coupon",
                 "user.points", "user.favorite", "user.history", "user.setting", "user.auth"],
    "PAYMENT_SYS": ["pay.create", "pay.query", "pay.refund", "pay.callback", "pay.bill",
                    "pay.channel", "pay.balance", "pay.transfer", "pay.withdraw", "pay.recharge"],
    "LOGISTICS_SYS": ["logistics.query", "logistics.track", "logistics.create", "logistics.cancel",
                      "logistics.estimate", "logistics.address", "logistics.route", "logistics.sign",
                      "logistics.return", "logistics.batch"],
    "INVENTORY_SYS": ["inventory.query", "inventory.deduct", "inventory.restore", "inventory.sync",
                      "inventory.warehouse", "inventory.transfer", "inventory.check", "inventory.adjust",
                      "inventory.forecast", "inventory.alert"],
    "MARKETING_SYS": ["coupon.list", "coupon.receive", "coupon.use", "activity.list", "activity.detail",
                      "activity.join", "banner.list", "push.send", "sms.send", "reward.query"],
    "FINANCE_SYS": ["finance.balance", "finance.statement", "finance.transfer", "finance.frozen",
                    "finance.unfrozen", "finance.settle", "finance.commission", "finance.tax",
                    "finance.invoice", "finance.audit"],
    "RISK_SYS": ["risk.check", "risk.score", "risk.blacklist", "risk.whitelist", "risk.rule",
                 "risk.alert", "risk.verify", "risk.device", "risk.behavior", "risk.report"],
    "REPORT_SYS": ["report.daily", "report.weekly", "report.monthly", "report.realtime",
                   "report.export", "report.custom", "report.compare", "report.trend",
                   "report.rank", "report.summary"],
}

# ── JSON 报文生成函数（3 种类型） ───────────────────────────────

def generate_flat_response(api_code):
    """类型 A - 扁平嵌套（约 40% 接口）"""
    fields = {"code": "0", "message": "success"}
    data = {}
    for i in range(random.randint(10, 30)):
        field_name = f"field_{i:02d}"
        r = random.random()
        if r < 0.15:
            data[field_name] = None
        elif r < 0.25:
            data[field_name] = ""
        else:
            data[field_name] = f"value_{random.randint(1000, 9999)}"
    fields["data"] = data
    return json.dumps(fields, ensure_ascii=False)


def generate_array_response(api_code):
    """类型 B - 含数组（约 35% 接口）"""
    fields = {"code": "0", "message": "success"}
    data = {"total": 0, "items": []}
    array_len = random.randint(1, 8)
    for j in range(array_len):
        item = {}
        for i in range(random.randint(8, 20)):
            field_name = f"attr_{i:02d}"
            r = random.random()
            if r < 0.12:
                item[field_name] = None
            elif r < 0.20:
                item[field_name] = ""
            else:
                item[field_name] = f"v_{random.randint(100, 999)}"
        data["items"].append(item)
    data["total"] = array_len
    fields["data"] = data
    return json.dumps(fields, ensure_ascii=False)


def generate_mixed_response(api_code):
    """类型 C - 混合嵌套（约 25% 接口）"""
    fields = {"code": "0", "message": "success"}
    data = {
        "mainInfo": {
            "id": f"ID{random.randint(10000, 99999)}",
            "name": None if random.random() < 0.1 else f"name_{random.randint(1, 100)}",
            "status": random.choice(["ACTIVE", "INACTIVE", None]),
        },
        "details": [],
    }
    detail_count = random.randint(0, 5)
    for d in range(detail_count):
        detail = {"subItems": []}
        sub_count = random.randint(1, 3)
        for s in range(sub_count):
            sub = {}
            for i in range(random.randint(5, 15)):
                f = f"prop_{i:02d}"
                r = random.random()
                if r < 0.18:
                    sub[f] = None
                elif r < 0.28:
                    sub[f] = ""
                else:
                    sub[f] = random.randint(1, 1000)
            detail["subItems"].append(sub)
        data["details"].append(detail)
    fields["data"] = data
    return json.dumps(fields, ensure_ascii=False)


# ── 为每个接口分配类型（A/B/C） ────────────────────────────────

def assign_types():
    """将所有接口按 40/35/25 比例分配类型"""
    all_apis = []
    for system, apis in API_GROUPS.items():
        for api in apis:
            all_apis.append((api, system))

    random.shuffle(all_apis)
    n = len(all_apis)
    n_a = int(n * 0.40)
    n_b = int(n * 0.35)

    api_type_map = {}
    for i, (api_code, system) in enumerate(all_apis):
        if i < n_a:
            api_type_map[api_code] = (generate_flat_response, system)
        elif i < n_a + n_b:
            api_type_map[api_code] = (generate_array_response, system)
        else:
            api_type_map[api_code] = (generate_mixed_response, system)
    return api_type_map


# ── 批量插入并带重试 ──────────────────────────────────────────

INSERT_SQL = """
INSERT INTO t_gateway_transaction
    (request_id, api_code, request_time, response_body, response_code, upstream_system, status)
VALUES
    (%s, %s, %s, %s, %s, %s, %s)
"""


def execute_batch_with_retry(conn, batch, max_retries=3):
    """执行批量插入，失败时等待并重试，返回 conn"""
    for attempt in range(max_retries):
        try:
            conn.ping()
            with conn.cursor() as cur:
                cur.executemany(INSERT_SQL, batch)
            conn.commit()
            return conn
        except Exception as e:
            wait = (attempt + 1) * 5
            print(f"    [重试 {attempt+1}/{max_retries}] 插入失败({e})，等待 {wait}s...")
            time.sleep(wait)
            try:
                conn = pymysql.connect(**DB_CONFIG)
            except Exception:
                pass
    raise RuntimeError(f"批量插入失败，已重试 {max_retries} 次")


# ── 主流程 ────────────────────────────────────────────────────────

def main():
    api_type_map = assign_types()
    total_apis = len(api_type_map)
    total_records = total_apis * RECORDS_PER_API

    print(f"接口数量: {total_apis}")
    print(f"每接口记录数: {RECORDS_PER_API:,}")
    print(f"预计总记录数: {total_records:,}")
    print(f"批量大小: {BATCH_SIZE:,}")
    print(f"暂停策略: 每 {PAUSE_EVERY_N_APIS} 个接口暂停 {PAUSE_DURATION}s")
    print(f"连接 MySQL: {DB_CONFIG['host']}:{DB_CONFIG['port']}/{DB_CONFIG['database']}")
    print("-" * 60)

    conn = pymysql.connect(**DB_CONFIG)

    # 设置全局参数减轻 MySQL 压力
    try:
        with conn.cursor() as c:
            c.execute("SET GLOBAL innodb_flush_log_at_trx_commit=2")
            c.execute("SET GLOBAL sync_binlog=0")
        print("已设置 InnoDB flush 优化参数")
    except Exception as e:
        print(f"设置全局参数跳过(无权限): {e}")

    # 清空旧数据（幂等）
    print("清空 t_gateway_transaction 表...")
    with conn.cursor() as c:
        c.execute("TRUNCATE TABLE t_gateway_transaction")
    conn.commit()
    print("清空完成\n")

    total_inserted = 0
    start_time = time.time()
    apis_done = 0

    try:
        for api_code, (gen_func, upstream) in api_type_map.items():
            batch = []
            api_inserted = 0

            for _ in range(RECORDS_PER_API):
                request_id = str(uuid.uuid4())
                request_time = BASE_DATE + timedelta(seconds=random.randint(0, 86399))

                is_fail = random.random() < 0.05
                if is_fail:
                    response_body = None
                    status = 1
                else:
                    response_body = gen_func(api_code)
                    status = 0

                batch.append((
                    request_id, api_code, request_time,
                    response_body, "000000", upstream, status,
                ))

                if len(batch) >= BATCH_SIZE:
                    conn = execute_batch_with_retry(conn, batch)
                    api_inserted += len(batch)
                    total_inserted += len(batch)
                    batch.clear()

            # flush remaining
            if batch:
                conn = execute_batch_with_retry(conn, batch)
                api_inserted += len(batch)
                total_inserted += len(batch)

            apis_done += 1
            elapsed = time.time() - start_time
            pct = total_inserted * 100 // total_records
            speed = total_inserted / elapsed if elapsed > 0 else 0
            print(f"  [{api_code:>20s}] {api_inserted:>6,} 条  |  "
                  f"总计: {total_inserted:>10,} ({pct:>3d}%)  {speed:,.0f} 条/秒")

            # 每 N 个接口暂停，给 MySQL 喘息空间
            if apis_done % PAUSE_EVERY_N_APIS == 0:
                print(f"  >>> 阶段暂停 {PAUSE_DURATION}s（已完成 {apis_done} 个接口）...")
                time.sleep(PAUSE_DURATION)

        elapsed = time.time() - start_time
        print("-" * 60)
        print(f"全部插入完成: {total_inserted:,} 条")
        print(f"总耗时: {elapsed:.1f}s ({elapsed/60:.1f} 分钟)")
        print(f"平均速度: {total_inserted/elapsed:,.0f} 条/秒")

        # ── 验证 ──
        print("\n" + "=" * 60)
        print("数据验证")
        print("=" * 60)

        conn.ping()
        with conn.cursor() as vc:
            vc.execute("SELECT COUNT(*) FROM t_gateway_transaction")
            total = vc.fetchone()[0]
            print(f"\nt_gateway_transaction 总记录数: {total:,}")

            vc.execute(
                "SELECT api_code, COUNT(*) AS cnt "
                "FROM t_gateway_transaction "
                "GROUP BY api_code ORDER BY cnt DESC"
            )
            rows = vc.fetchall()
            print(f"\n各接口记录数（共 {len(rows)} 个接口）:")
            for ac, cnt in rows[:20]:
                print(f"  {ac}: {cnt:,}")
            if len(rows) > 20:
                print(f"  ... 及其他 {len(rows) - 20} 个接口")

            vc.execute(
                "SELECT status, COUNT(*) AS cnt "
                "FROM t_gateway_transaction "
                "GROUP BY status ORDER BY status"
            )
            print("\n状态分布:")
            for status, cnt in vc.fetchall():
                label = "失败" if status == 1 else "成功"
                pct = cnt * 100.0 / total if total > 0 else 0
                print(f"  {label}(status={status}): {cnt:,} ({pct:.1f}%)")

            vc.execute(
                "SELECT upstream_system, COUNT(*) AS cnt "
                "FROM t_gateway_transaction "
                "GROUP BY upstream_system ORDER BY cnt DESC"
            )
            print("\n各系统记录数:")
            for system, cnt in vc.fetchall():
                print(f"  {system}: {cnt:,}")

    finally:
        conn.close()

    print("\n性能测试数据生成完毕！")


if __name__ == "__main__":
    main()
