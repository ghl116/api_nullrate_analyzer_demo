#!/usr/bin/env python3
"""
数据生成脚本 - 替代 V2__insert_test_data.sql
用于在 mandydb 中生成模拟网关交易数据，覆盖扁平JSON、嵌套对象、数组对象等场景。

用法:
    python3 generate_test_data.py

前置条件:
    pip3 install pymysql
"""

import json
import random
import uuid
from datetime import datetime, timedelta

try:
    import pymysql
except ImportError:
    print("请先安装 pymysql: pip3 install pymysql")
    exit(1)

# ============ 配置 ============
DB_HOST = "127.0.0.1"
DB_PORT = 3306
DB_USER = "root"
DB_PASSWORD = "mandy"
DB_NAME = "mandydb"

# 每个接口的交易条数
RECORDS_PER_API = 500

# ============ 建表 DDL ============
DDL_STATEMENTS = [
    """CREATE TABLE IF NOT EXISTS t_gateway_transaction (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    request_id      VARCHAR(64)  NOT NULL,
    api_code        VARCHAR(128) NOT NULL,
    request_time    DATETIME     NOT NULL,
    response_body   TEXT,
    response_code   VARCHAR(32),
    upstream_system VARCHAR(64),
    status          TINYINT,
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_api_time (api_code, request_time),
    INDEX idx_request_time (request_time)
)""",
    """CREATE TABLE IF NOT EXISTS t_api_field_meta (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    api_code        VARCHAR(128) NOT NULL,
    field_path      VARCHAR(256) NOT NULL,
    field_type      VARCHAR(32),
    is_array_item   TINYINT      DEFAULT 0,
    description     VARCHAR(256),
    is_active       TINYINT      DEFAULT 1,
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    update_time     DATETIME     DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    UNIQUE KEY uk_api_field (api_code, field_path)
)""",
    """CREATE TABLE IF NOT EXISTS t_field_null_rate_stat (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    stat_date       DATE         NOT NULL,
    api_code        VARCHAR(128) NOT NULL,
    field_path      VARCHAR(256) NOT NULL,
    total_count     INT          NOT NULL,
    null_count      INT          NOT NULL,
    null_rate       DECIMAL(6,4) NOT NULL,
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP,
    UNIQUE KEY uk_date_api_field (stat_date, api_code, field_path),
    INDEX idx_api_date (api_code, stat_date)
)""",
    """CREATE TABLE IF NOT EXISTS t_stat_task_log (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    stat_date       DATE         NOT NULL,
    api_code        VARCHAR(128),
    task_status     TINYINT      NOT NULL,
    total_records   INT          DEFAULT 0,
    processed_count INT          DEFAULT 0,
    error_count     INT          DEFAULT 0,
    start_time      DATETIME,
    end_time        DATETIME,
    error_msg       TEXT,
    INDEX idx_stat_date (stat_date)
)""",
]

# ============ 数据生成函数 ============

NAMES = ["张三", "李四", "王五", "赵六", "孙七", "周八", "吴九", "郑十", "钱一", "冯二"]
PRODUCTS = ["手机", "笔记本", "耳机", "键盘", "鼠标", "显示器", "平板", "音箱", "摄像头", "充电器"]
CATEGORIES = ["数码", "配件", "办公", "生活", "电子"]
STATUSES = ["PAID", "UNPAID", "SHIPPED", "COMPLETED", "CANCELLED"]
PROVINCES = ["广东", "北京", "上海", "浙江", "江苏", "四川", "湖北"]
CITIES = ["深圳", "广州", "北京", "上海", "杭州", "南京", "成都", "武汉"]
DISTRICTS = ["南山区", "福田区", "朝阳区", "海淀区", "浦东新区", "西湖区", "武侯区", ""]
TAGS = ["VIP", "高风险", "优质", "新客", "活跃", "沉默"]


def maybe_null(value, null_rate=0.2):
    """按概率返回 null"""
    return None if random.random() < null_rate else value


def generate_user_info():
    """生成 user.info 接口的返回报文（扁平 + 嵌套对象 + 数组）"""
    addresses = []
    addr_count = random.randint(0, 3)
    for _ in range(addr_count):
        addresses.append({
            "province": random.choice(PROVINCES),
            "city": random.choice(CITIES),
            "district": maybe_null(random.choice(DISTRICTS), 0.3),
            "detail": maybe_null(f"XX路{random.randint(1, 200)}号", 0.7),
        })

    tag_count = random.randint(0, 4)
    tags = random.sample(TAGS, min(tag_count, len(TAGS)))

    return {
        "code": "0",
        "message": "success",
        "data": {
            "userId": f"U{random.randint(10000, 99999)}",
            "userName": random.choice(NAMES),
            "email": maybe_null(f"user{random.randint(1000, 9999)}@example.com", 0.25),
            "age": random.randint(18, 65),
            "addresses": addresses,
            "tags": tags,
        },
    }


def generate_order_query():
    """生成 order.query 接口的返回报文（扁平 + 嵌套对象）"""
    order_id = f"ORD{datetime.now().strftime('%Y%m%d')}{random.randint(10000, 99999)}"
    create_time = (datetime(2026, 6, 28) - timedelta(days=random.randint(0, 30))).strftime("%Y-%m-%d %H:%M:%S")
    pay_time = maybe_null(
        (datetime.strptime(create_time, "%Y-%m-%d %H:%M:%S") + timedelta(minutes=random.randint(1, 120))).strftime(
            "%Y-%m-%d %H:%M:%S"
        ),
        0.3,
    )

    return {
        "code": "0",
        "message": "success",
        "data": {
            "orderId": order_id,
            "orderAmount": round(random.uniform(10, 5000), 2),
            "orderStatus": random.choice(STATUSES),
            "buyerName": random.choice(NAMES),
            "buyerPhone": maybe_null(f"1{random.choice(['38', '39', '58', '59', '70', '71', '88', '89'])}{random.randint(10000000, 99999999)}", 0.2),
            "shippingAddress": maybe_null(f"{random.choice(PROVINCES)}省{random.choice(CITIES)}市XX路{random.randint(1, 100)}号", 0.85),
            "createTime": create_time,
            "payTime": pay_time,
            "remark": maybe_null(random.choice(["请尽快发货", "周末配送", "易碎品轻放", "加急", ""]), 0.8),
        },
    }


def generate_product_list():
    """生成 product.list 接口的返回报文（嵌套数组对象）"""
    item_count = random.randint(2, 6)
    items = []
    for _ in range(item_count):
        items.append({
            "productId": f"P{random.randint(1000, 9999)}",
            "productName": maybe_null(random.choice(PRODUCTS), 0.15),
            "price": round(random.uniform(10, 10000), 2),
            "stock": maybe_null(random.randint(0, 1000), 0.1),
            "category": maybe_null(random.choice(CATEGORIES), 0.15),
            "description": maybe_null(f"{random.choice(PRODUCTS)} 高品质版", 0.65),
        })

    return {
        "code": "0",
        "message": "success",
        "data": {
            "total": item_count,
            "items": items,
        },
    }


GENERATORS = {
    "user.info": (generate_user_info, "USER_SYS"),
    "order.query": (generate_order_query, "ORDER_SYS"),
    "product.list": (generate_product_list, "PRODUCT_SYS"),
}


def main():
    print(f"连接 MySQL: {DB_HOST}:{DB_PORT}/{DB_NAME}")
    conn = pymysql.connect(host=DB_HOST, port=DB_PORT, user=DB_USER, password=DB_PASSWORD)
    cur = conn.cursor()

    # 1. 创建数据库
    cur.execute(f"CREATE DATABASE IF NOT EXISTS `{DB_NAME}` DEFAULT CHARACTER SET utf8mb4")
    cur.execute(f"USE `{DB_NAME}`")
    print("数据库 mandydb 就绪")

    # 2. 创建表
    for ddl in DDL_STATEMENTS:
        cur.execute(ddl)
    conn.commit()
    print("4 张表创建完成")

    # 3. 清空交易表（幂等）
    cur.execute("DELETE FROM t_gateway_transaction")
    conn.commit()

    # 4. 生成交易数据
    base_time = datetime(2026, 6, 28, 0, 0, 0)
    insert_sql = """INSERT INTO t_gateway_transaction 
        (request_id, api_code, request_time, response_body, response_code, upstream_system, status)
        VALUES (%s, %s, %s, %s, %s, %s, %s)"""

    total = 0
    for api_code, (gen_func, upstream) in GENERATORS.items():
        batch = []
        for i in range(RECORDS_PER_API):
            req_time = base_time + timedelta(
                hours=random.randint(0, 23),
                minutes=random.randint(0, 59),
                seconds=random.randint(0, 59),
            )
            body = json.dumps(gen_func(), ensure_ascii=False)
            batch.append((str(uuid.uuid4()), api_code, req_time, body, "000000", upstream, 0))

        cur.executemany(insert_sql, batch)
        conn.commit()
        total += len(batch)
        print(f"  {api_code}: 插入 {len(batch)} 条交易记录")

    print(f"\n共插入 {total} 条交易记录")

    # 5. 验证
    cur.execute("SELECT api_code, COUNT(*) FROM t_gateway_transaction GROUP BY api_code")
    for row in cur.fetchall():
        print(f"  {row[0]}: {row[1]} 条")

    cur.close()
    conn.close()
    print("\n数据生成完成！可启动应用后调用 discover-fields 和 trigger 接口完成字段发现与统计。")


if __name__ == "__main__":
    main()
