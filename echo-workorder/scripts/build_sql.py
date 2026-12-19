# -*- coding: utf-8 -*-
"""Merge the Spring SQL-init scripts into a standalone MySQL setup file."""
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
schema = (ROOT / "backend/src/main/resources/db/schema.sql").read_text(encoding="utf-8")
data = (ROOT / "backend/src/main/resources/db/data.sql").read_text(encoding="utf-8")

HEADER = """-- ============================================================
-- 回声工单 · 完整数据库初始化脚本
-- 适用：MySQL 8.0+；字符集 utf8mb4
-- 用法：mysql -uroot -p --default-character-set=utf8mb4 < sql/echo_workorder.sql
-- 说明：包含建库、全部表结构以及演示初始化数据，可重复执行。
-- 演示账号密码统一为 本地演示密码（不随仓库分发）（BCrypt 哈希存储）。
-- 与 backend/src/main/resources/db/schema.sql、data.sql 保持一致，
-- 由 scripts/build_sql.py 合并生成。
-- ============================================================
CREATE DATABASE IF NOT EXISTS echo_workorder DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE echo_workorder;

"""

if __name__ == "__main__":
    output = HEADER + schema.rstrip() + "\n\n" + data.rstrip() + "\n"
    target = ROOT / "sql/echo_workorder.sql"
    target.write_text(output, encoding="utf-8")
    print(f"已生成 {target}（{len(output.encode('utf-8'))} 字节）")
