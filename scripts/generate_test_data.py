#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
生成模拟测试数据，向 t_gateway_transaction 表插入约1500条记录。
覆盖3个接口：order.query / product.list / user.info
"""

import json
import random
import uuid
from datetime import datetime, timedelta

import pymysql

# ── 数据库连接配置 ──────────────────────────────────────────────
DB_CONFIG = {
    "host": "127.0.0.1",
    "port": 3306,
    "user": "root",
    "password": "mandy",
    "database": "mandydb",
    "charset": "utf8mb4",
}

RECORDS_PER_API = 500
BASE_DATE = datetime(2026, 6, 28, 0, 0, 0)

# ── 工具函数 ─────────────────────────────────────────────────────

def random_time():
    """返回 2026-06-28 当天的随机时间"""
    seconds = random.randint(0, 86399)
    return BASE_DATE + timedelta(seconds=seconds)


def null_if(prob):
    """以 prob 概率返回 None"""
    return None if random.random() < prob else None  # placeholder, callers inline


def maybe(prob, value_fn, default=None):
    """以 prob 概率返回 default，否则返回 value_fn()"""
    return default if random.random() < prob else value_fn()


# ── 接口1: order.query ──────────────────────────────────────────

PROVINCES = ["广东", "北京", "上海", "浙江", "江苏", "四川", "湖北"]
CITIES = ["深圳", "北京", "上海", "杭州", "南京", "成都", "武汉"]
ORDER_STATUSES = ["PAID", "UNPAID", "SHIPPED", "COMPLETED", "CANCELLED"]
BUYER_NAMES = ["张三", "李四", "王五", "赵六", "孙七", "周八", "吴九", "郑十"]


def gen_order_query():
    """生成 order.query 响应体"""
    order_id = f"ORD{datetime(2026,6,28).strftime('%Y%m%d')}{random.randint(1,99999):05d}"
    data = {
        "orderId": order_id,
        "orderAmount": round(random.uniform(10, 9999), 2),
        "orderStatus": random.choice(ORDER_STATUSES),
        "buyerName": random.choice(BUYER_NAMES),
        "buyerPhone": maybe(0.20, lambda: f"1{random.randint(30,99)}{random.randint(10000000,99999999)}"),
        "shippingAddress": maybe(0.10, lambda: random.choice(["", ""]),  # 10% 空字符串
                               default=f"{random.choice(PROVINCES)}{random.choice(CITIES)}某某路{random.randint(1,999)}号"),
        "createTime": (BASE_DATE + timedelta(hours=random.randint(0, 23),
                                              minutes=random.randint(0, 59))).strftime("%Y-%m-%d %H:%M:%S"),
        "payTime": maybe(0.30, lambda: (BASE_DATE + timedelta(hours=random.randint(0, 23),
                                                               minutes=random.randint(0, 59))).strftime("%Y-%m-%d %H:%M:%S")),
        "remark": maybe(0.50, lambda: "",  # 50% 空
                        default=random.choice(["请尽快发货", "需要发票", "易碎品小心包装", "加急订单", ""]),
                        ),
    }
    # 保证 remark 空字符串概率准确：maybe 已处理 default=None 的情况，这里 remark 空 = None→""
    # 重新处理 remark：50% 为空（None 或 ""）
    if random.random() < 0.50:
        data["remark"] = "" if random.random() < 0.5 else None

    return {"code": "0", "message": "success", "data": data}


# ── 接口2: product.list ──────────────────────────────────────────

PRODUCT_NAMES = ["手机", "耳机", "笔记本", "平板", "键盘", "鼠标", "显示器",
                 "充电线", "保护套", "音响", "摄像头", "硬盘", "U盘", "路由器"]
CATEGORIES = ["电子产品", "配件", "外设", "存储", "网络设备", ""]


def gen_product_item(idx):
    """生成单个商品条目"""
    return {
        "productId": maybe(0.05, lambda: f"P{random.randint(1000,9999)}"),
        "productName": maybe(0.15, lambda: random.choice(PRODUCT_NAMES)),
        "price": round(random.uniform(0, 9999), 2),
        "stock": maybe(0.10, lambda: random.randint(0, 999)),
        "category": maybe(0.10, lambda: random.choice(CATEGORIES), default=random.choice(CATEGORIES)),
        "description": maybe(0.40, lambda: "",  # 40% null 或 ""
                             default=random.choice([
                                 "热销产品", "新品上市", "限时折扣", "库存紧张",
                                 "经典款", "旗舰产品", "高性价比", "",
                             ])),
    }


def gen_product_list():
    """生成 product.list 响应体"""
    n = random.randint(1, 5)
    items = [gen_product_item(i) for i in range(n)]
    data = {"total": n, "items": items}
    return {"code": "0", "message": "success", "data": data}


# ── 接口3: user.info ──────────────────────────────────────────────

USER_NAMES = ["李四", "王芳", "张伟", "刘洋", "陈静", "杨磊", "黄丽", "周杰"]
TAG_POOL = ["VIP", "优质用户", "新用户", "高风险", "黑名单", "活跃用户", "沉睡用户"]


def gen_address():
    province = random.choice(PROVINCES)
    city = random.choice(CITIES)
    return {
        "province": province,
        "city": city,
        "district": maybe(0.20, lambda: random.choice(["南山区", "福田区", "朝阳区", "海淀区", "浦东新区", "天河区", ""])),
        "detail": maybe(0.30, lambda: "",
                        default=f"{random.choice(['中山路', '人民路', '解放路', '建设路'])}{random.randint(1,999)}号"),
    }


def gen_user_info():
    """生成 user.info 响应体"""
    n_addr = random.randint(0, 3)
    addresses = [gen_address() for _ in range(n_addr)]

    # tags: 10% 为空数组
    if random.random() < 0.10:
        tags = []
    else:
        tags = random.sample(TAG_POOL, k=random.randint(1, 3))

    data = {
        "userId": f"U{random.randint(1000,9999)}",
        "userName": random.choice(USER_NAMES),
        "email": maybe(0.25, lambda: f"user{random.randint(1,9999)}@example.com"),
        "age": random.randint(18, 65),
        "addresses": addresses,
        "tags": tags,
    }
    return {"code": "0", "message": "success", "data": data}


# ── 主流程 ────────────────────────────────────────────────────────

API_SPECS = [
    ("order.query",   "ORDER_SYS",   gen_order_query),
    ("product.list",  "PRODUCT_SYS", gen_product_list),
    ("user.info",     "USER_SYS",    gen_user_info),
]


def generate_rows():
    rows = []
    for api_code, upstream, gen_fn in API_SPECS:
        for _ in range(RECORDS_PER_API):
            is_fail = random.random() < 0.05
            response_body = None if is_fail else json.dumps(gen_fn(), ensure_ascii=False)
            rows.append((
                str(uuid.uuid4()),        # request_id
                api_code,                 # api_code
                random_time(),            # request_time
                response_body,            # response_body
                "000000",                 # response_code
                upstream,                 # upstream_system
                1 if is_fail else 0,      # status
            ))
    return rows


INSERT_SQL = """
INSERT INTO t_gateway_transaction
    (request_id, api_code, request_time, response_body, response_code, upstream_system, status)
VALUES
    (%s, %s, %s, %s, %s, %s, %s)
"""


def main():
    rows = generate_rows()
    print(f"共生成 {len(rows)} 条待插入记录")

    conn = pymysql.connect(**DB_CONFIG)
    try:
        with conn.cursor() as cur:
            cur.executemany(INSERT_SQL, rows)
        conn.commit()
        print(f"成功插入 {len(rows)} 条记录")

        # ── 验证 ──
        with conn.cursor() as cur:
            cur.execute("SELECT COUNT(*) FROM t_gateway_transaction")
            total = cur.fetchone()[0]
            print(f"\n[验证] t_gateway_transaction 总记录数: {total}")

            cur.execute(
                "SELECT api_code, COUNT(*) AS cnt "
                "FROM t_gateway_transaction "
                "GROUP BY api_code ORDER BY api_code"
            )
            print("\n各接口记录数:")
            for api_code, cnt in cur.fetchall():
                print(f"  {api_code}: {cnt}")

            cur.execute(
                "SELECT status, COUNT(*) AS cnt "
                "FROM t_gateway_transaction "
                "GROUP BY status ORDER BY status"
            )
            print("\n状态分布:")
            for status, cnt in cur.fetchall():
                label = "失败" if status == 1 else "成功"
                print(f"  {label}(status={status}): {cnt}")
    finally:
        conn.close()

    print("\n数据生成完毕！")


if __name__ == "__main__":
    main()
