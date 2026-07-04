import pymysql

conn = pymysql.connect(host='127.0.0.1', port=3306, user='root', password='mandy', database='mandydb')
cur = conn.cursor()

# 删除前统计
cur.execute("SELECT COUNT(*) FROM t_gateway_transaction WHERE status=1")
print(f"将删除 {cur.fetchone()[0]} 条 status=1 的记录")

# 删除
cur.execute("DELETE FROM t_gateway_transaction WHERE status=1")
conn.commit()
print(f"已删除 {cur.rowcount} 条记录")

# 删除后统计
cur.execute("SELECT COUNT(*) FROM t_gateway_transaction")
print(f"剩余记录数: {cur.fetchone()[0]}")

# product.list 记录数
cur.execute("SELECT COUNT(*) FROM t_gateway_transaction WHERE api_code='product.list'")
print(f"product.list 记录数: {cur.fetchone()[0]}")

conn.close()
