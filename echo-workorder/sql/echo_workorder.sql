-- ============================================================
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

-- 回声工单 · 数据库结构（MySQL 8.0，可重复执行）
CREATE TABLE IF NOT EXISTS sys_user (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(50) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    display_name VARCHAR(50) NOT NULL,
    phone VARCHAR(20) NULL,
    role VARCHAR(20) NOT NULL COMMENT 'REPORTER / DISPATCHER / TECHNICIAN',
    title VARCHAR(80) NULL,
    skill_tags VARCHAR(255) NULL COMMENT '维修技能标签，英文逗号分隔',
    active TINYINT(1) NOT NULL DEFAULT 1,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    KEY idx_user_role (role, active)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS campus_location (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    building VARCHAR(50) NOT NULL,
    floor_label VARCHAR(20) NULL,
    area_name VARCHAR(80) NOT NULL,
    full_name VARCHAR(150) NOT NULL,
    aliases VARCHAR(600) NULL COMMENT '口语地点别名，逗号分隔',
    active TINYINT(1) NOT NULL DEFAULT 1,
    UNIQUE KEY uk_location_full_name (full_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS fault_category (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    code VARCHAR(30) NOT NULL UNIQUE,
    name VARCHAR(50) NOT NULL,
    description VARCHAR(255) NULL,
    default_urgency VARCHAR(16) NOT NULL DEFAULT 'NORMAL',
    required_skill VARCHAR(50) NOT NULL,
    keywords VARCHAR(1000) NULL COMMENT '分诊关键词，逗号分隔',
    risk_keywords VARCHAR(1000) NULL COMMENT '安全风险关键词，逗号分隔',
    safety_tip VARCHAR(500) NULL,
    active TINYINT(1) NOT NULL DEFAULT 1
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ticket (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_no VARCHAR(40) NOT NULL,
    title VARCHAR(120) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    reporter_id BIGINT NOT NULL,
    location_id BIGINT NULL,
    location_text VARCHAR(150) NULL,
    category_id BIGINT NOT NULL,
    urgency VARCHAR(16) NOT NULL,
    status VARCHAR(24) NOT NULL,
    safety_flag TINYINT(1) NOT NULL DEFAULT 0,
    source VARCHAR(16) NOT NULL DEFAULT 'TEXT',
    ai_confidence INT NULL,
    ai_signals VARCHAR(1000) NULL,
    assignee_id BIGINT NULL,
    created_at DATETIME NOT NULL,
    updated_at DATETIME NOT NULL,
    assigned_at DATETIME NULL,
    resolved_at DATETIME NULL,
    closed_at DATETIME NULL,
    satisfaction TINYINT NULL,
    feedback VARCHAR(500) NULL,
    merged_into_id BIGINT NULL COMMENT '重复报修并入的主工单 id；仅 MERGED 状态非空',
    merged_at DATETIME NULL,
    recurrence_of_id BIGINT NULL COMMENT 'v1.6 回声复诊：本返修票由哪张已闭环工单复发而来',
    UNIQUE KEY uk_ticket_no (ticket_no),
    KEY idx_ticket_reporter (reporter_id, created_at),
    KEY idx_ticket_assignee (assignee_id, status),
    KEY idx_ticket_status (status, urgency),
    KEY idx_ticket_created (created_at),
    KEY idx_ticket_merged_into (merged_into_id),
    KEY idx_ticket_recurrence_of (recurrence_of_id),
    CONSTRAINT fk_ticket_reporter FOREIGN KEY (reporter_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ticket_location FOREIGN KEY (location_id) REFERENCES campus_location (id),
    CONSTRAINT fk_ticket_category FOREIGN KEY (category_id) REFERENCES fault_category (id),
    CONSTRAINT fk_ticket_assignee FOREIGN KEY (assignee_id) REFERENCES sys_user (id),
    CONSTRAINT fk_ticket_merged_into FOREIGN KEY (merged_into_id) REFERENCES ticket (id),
    CONSTRAINT fk_ticket_recurrence_of FOREIGN KEY (recurrence_of_id) REFERENCES ticket (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS ticket_event (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    actor_id BIGINT NULL,
    event_type VARCHAR(24) NOT NULL,
    content VARCHAR(1200) NULL,
    created_at DATETIME NOT NULL,
    KEY idx_event_ticket (ticket_id, created_at),
    CONSTRAINT fk_event_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE CASCADE,
    CONSTRAINT fk_event_actor FOREIGN KEY (actor_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS voice_record (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NULL,
    uploader_id BIGINT NOT NULL,
    kind VARCHAR(16) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / REPORT / PROGRESS',
    original_name VARCHAR(200) NULL,
    stored_name VARCHAR(200) NOT NULL,
    mime_type VARCHAR(100) NULL,
    size_bytes BIGINT NULL,
    duration_ms INT NULL,
    transcript TEXT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'SUCCESS',
    created_at DATETIME NOT NULL,
    KEY idx_voice_ticket (ticket_id),
    KEY idx_voice_uploader (uploader_id),
    CONSTRAINT fk_voice_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE SET NULL,
    CONSTRAINT fk_voice_uploader FOREIGN KEY (uploader_id) REFERENCES sys_user (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- v1.2 共鸣回声：同一报修人只可对同一主工单共鸣一次；可附一句补充与一段草稿原声。
CREATE TABLE IF NOT EXISTS ticket_resonance (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    note VARCHAR(240) NULL,
    voice_id BIGINT NULL,
    created_at DATETIME NOT NULL,
    UNIQUE KEY uk_resonance_ticket_reporter (ticket_id, reporter_id),
    KEY idx_resonance_ticket (ticket_id, created_at),
    KEY idx_resonance_reporter (reporter_id),
    CONSTRAINT fk_resonance_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE CASCADE,
    CONSTRAINT fk_resonance_reporter FOREIGN KEY (reporter_id) REFERENCES sys_user (id),
    CONSTRAINT fk_resonance_voice FOREIGN KEY (voice_id) REFERENCES voice_record (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS auth_session (
    token VARCHAR(64) PRIMARY KEY,
    user_id BIGINT NOT NULL,
    expires_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL,
    KEY idx_session_expire (expires_at),
    CONSTRAINT fk_session_user FOREIGN KEY (user_id) REFERENCES sys_user (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- v1.6 回声不息：诚实闭环不是“点完验收就结束”，而是修后追踪一次是否复发。
-- 每张已闭环工单一份复诊计划；报修人本人可确认“已康复”或“又出现了”。
CREATE TABLE IF NOT EXISTS ticket_recheck (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    ticket_id BIGINT NOT NULL,
    reporter_id BIGINT NOT NULL,
    due_at DATETIME NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING待复诊 / RECOVERED已康复 / RECURRED复发已建返修票',
    note VARCHAR(500) NULL,
    created_at DATETIME NOT NULL,
    responded_at DATETIME NULL,
    followup_ticket_id BIGINT NULL,
    UNIQUE KEY uk_recheck_ticket (ticket_id),
    KEY idx_recheck_reporter (reporter_id, status),
    KEY idx_recheck_due (status, due_at),
    CONSTRAINT fk_recheck_ticket FOREIGN KEY (ticket_id) REFERENCES ticket (id) ON DELETE CASCADE,
    CONSTRAINT fk_recheck_reporter FOREIGN KEY (reporter_id) REFERENCES sys_user (id),
    CONSTRAINT fk_recheck_followup FOREIGN KEY (followup_ticket_id) REFERENCES ticket (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 回声工单 · 演示初始化数据（可重复执行；演示账号密码统一为 本地演示密码（不随仓库分发））
SET NAMES utf8mb4;

INSERT IGNORE INTO sys_user (id, username, password_hash, display_name, phone, role, title, skill_tags, active, created_at) VALUES
(1, 'dispatcher', 'REPLACE_WITH_BCRYPT_HASH', '林晓岚', NULL, 'DISPATCHER', '后勤服务调度员', NULL, 1, NOW()),
(2, 'student', 'REPLACE_WITH_BCRYPT_HASH', '周予安', NULL, 'REPORTER', '本科生 · 报修人', NULL, 1, NOW()),
(6, 'student2', 'REPLACE_WITH_BCRYPT_HASH', '许知夏', NULL, 'REPORTER', '研究生 · 报修人', NULL, 1, NOW()),
(3, 'zhou', 'REPLACE_WITH_BCRYPT_HASH', '周海峰', NULL, 'TECHNICIAN', '水电维修技师', '给排水,用电照明', 1, NOW()),
(4, 'ma', 'REPLACE_WITH_BCRYPT_HASH', '马向东', NULL, 'TECHNICIAN', '综合维修技师', '门窗锁具,空调通风', 1, NOW()),
(5, 'he', 'REPLACE_WITH_BCRYPT_HASH', '何静', NULL, 'TECHNICIAN', '弱电维修技师', '弱电多媒体,综合维修', 1, NOW());

INSERT IGNORE INTO campus_location (id, building, floor_label, area_name, full_name, aliases, active) VALUES
(1, '图书馆', '一楼', '大厅', '图书馆一楼大厅', '图书馆一楼,图书馆1楼,图书馆大厅,图书馆一楼大厅', 1),
(2, '图书馆', '二楼', '自习区', '图书馆二楼自习区', '图书馆二楼,图书馆2楼,图书馆二楼自习区,图书馆自习区', 1),
(3, '图书馆', '三楼', '东侧洗手间', '图书馆三楼东侧洗手间', '图书馆三楼,图书馆3楼,图书馆三楼东侧洗手间,图书馆3楼东侧洗手间,图书馆三楼洗手间,三楼东侧洗手间,三楼洗手间', 1),
(4, '图书馆', '四楼', '阅览室', '图书馆四楼阅览室', '图书馆四楼,图书馆4楼,图书馆四楼阅览室,四楼阅览室', 1),
(5, '第一教学楼', '二楼', '203教室', '第一教学楼203教室', '第一教学楼203,第一教学楼203教室,一教203,一教203教室,教一203', 1),
(6, '第一教学楼', '一楼', '大厅', '第一教学楼一楼大厅', '第一教学楼一楼,第一教学楼1楼,第一教学楼大厅,一教一楼,一教1楼,一教大厅', 1),
(7, '第二教学楼', '三楼', '305教室', '第二教学楼305教室', '第二教学楼305,第二教学楼305教室,二教305,二教305教室', 1),
(8, '第二教学楼', '二楼', '洗手间', '第二教学楼二楼洗手间', '第二教学楼二楼洗手间,二教二楼洗手间,二教2楼洗手间', 1),
(9, '第三教学楼', '一楼', '101阶梯教室', '第三教学楼101阶梯教室', '第三教学楼101,第三教学楼101阶梯教室,三教101,三教101阶梯教室', 1),
(10, '实验楼', '四楼', '401实验室', '实验楼401实验室', '实验楼401,实验楼401实验室,实验楼四楼401,四楼401实验室,实验楼4楼401', 1),
(11, '实验楼', '二楼', '走廊', '实验楼二楼走廊', '实验楼二楼走廊,实验楼2楼走廊,实验楼二楼', 1),
(12, '学生公寓3号楼', '一楼', '水房', '学生公寓3号楼一楼水房', '学生公寓3号楼一楼水房,学生公寓3号楼水房,3号楼一楼水房,三号楼一楼水房,三舍一楼水房,3栋一楼水房', 1),
(13, '学生公寓3号楼', '四楼', '412室', '学生公寓3号楼412室', '学生公寓3号楼412,学生公寓3号楼412室,3号楼412,3号楼412室,三号楼412,三舍412,3栋412', 1),
(14, '第一食堂', '二楼', '餐厅', '第一食堂二楼餐厅', '第一食堂二楼,第一食堂2楼,第一食堂二楼餐厅,第一食堂餐厅,一食堂二楼', 1),
(15, '体育馆', '一楼', '入口大厅', '体育馆入口大厅', '体育馆大厅,体育馆入口,体育馆入口大厅,体育馆门口', 1),
(16, '艺术楼', '三楼', '302画室', '艺术楼302画室', '艺术楼302,艺术楼302画室,艺术楼三楼302', 1),
(17, '综合楼', '一楼', '报告厅', '综合楼报告厅', '综合楼报告厅,综合楼一楼报告厅,报告厅', 1);

INSERT IGNORE INTO fault_category (id, code, name, description, default_urgency, required_skill, keywords, risk_keywords, safety_tip, active) VALUES
(1, 'WATER', '给排水故障', '水龙头、管路、下水道、卫生间用水设施等给排水问题', 'NORMAL', '给排水',
 '水龙头,洗手台,水管,漏水,渗水,积水,下水道,地漏,马桶,水箱,冲水,堵塞,堵住,堵了,漫水,反味,返味,排水,水压,滴水,滴答,喷水,爆裂,水表,热水器,热水管,冷水管',
 '积水,漏水,滑倒,喷水,爆管,水管爆裂,严重漏水,渗水,漫水',
 '请先远离积水区域，不要赤脚涉水；如附近有电器或插座，请勿触碰并提醒周围同学绕行。', 1),
(2, 'ELECTRIC', '用电照明故障', '灯具、开关、插座、线路、电闸及停电等用电问题', 'NORMAL', '用电照明',
 '灯,日光灯,灯管,灯泡,灯光,照明,台灯,路灯,灯闪,闪烁,一直闪,插座,插排,开关,电闸,跳闸,停电,断电,没电,漏电,电线,线路,电表,接触不良,不亮',
 '漏电,冒烟,火花,烧焦,焦味,电线裸露,触电,跳闸,停电,插座发烫',
 '请勿触碰潮湿插座、开关或裸露电线；如发现冒烟、焦味或火花，请立即远离并联系现场工作人员。', 1),
(3, 'DOOR', '门窗锁具故障', '门锁、把手、合页、窗纱、玻璃及桌椅柜等五金问题', 'NORMAL', '门窗锁具',
 '门锁,门把,把手,房门,教室门,办公室门,宿舍门,门关不上,门打不开,门卡住,门坏了,窗户,窗纱,纱窗,玻璃,合页,铰链,插销,门牌,课桌,椅子,凳子,柜门,抽屉,窗帘,关不严,松动',
 '玻璃碎,玻璃破,玻璃裂,门框松动,门关不上,锁死,把手断,门脱落,窗脱落,合页断,门把松',
 '请勿强行拉拽门窗或玻璃，远离松动、破损部件，等待维修人员处理。', 1),
(4, 'HVAC', '空调通风故障', '空调、风扇、暖气、排风及通风设备故障', 'NORMAL', '空调通风',
 '空调,风扇,吊扇,电扇,通风,排风,新风,暖气,制冷,不制冷,制热,吹热风,不出风,出风,外机,遥控,风扇不转,异响,空调漏水',
 '强烈异响,风扇脱落,外机漏电,暖气漏水,冒烟,焦味',
 '请停止使用并远离异常设备，不要自行拆卸或触碰内部部件。', 1),
(5, 'NETWORK', '弱电多媒体故障', '网络、投影、电脑、音响及教室多媒体设备问题', 'NORMAL', '弱电多媒体',
 '网络,无线网,断网,网速,网线,宽带,wifi,wi-fi,投影,投影仪,幕布,电脑,显示器,屏幕,蓝屏,无信号,音响,话筒,麦克风,扩音,中控,多媒体,触控屏,展台,上网,连不上网',
 '冒烟,焦味,漏电,电线裸露,设备异味,插座发烫',
 '请勿随意拔插电源或拆卸设备，记录故障现象并等待弱电技术人员处理。', 1),
(6, 'FACILITY', '公共设施报修', '墙面地面、天花板、楼梯扶手、水池镜面等公共设施问题', 'NORMAL', '综合维修',
 '墙面,墙壁,天花板,地砖,地板,地面,墙皮,掉灰,破洞,瓷砖,台阶,楼梯,扶手,栏杆,围栏,井盖,垃圾桶,水槽,洗手池,镜子,镜面,挂钩,门禁,指示牌,吊顶,地毯,墙砖,楼梯间',
 '地砖翘起,地砖松动,地面塌陷,天花板脱落,吊顶脱落,扶手松动,栏杆松动,围栏损坏,井盖缺失,墙皮大面积脱落,台阶松动',
 '请绕行并远离松动、破损区域，必要时告知现场管理人员设置警示。', 1),
(7, 'OTHER', '其他报修', '暂时无法归类的现场问题，由调度员人工确认', 'LOW', '综合维修', NULL, NULL,
 '请先远离可能存在危险的区域，等待工作人员核实具体问题。', 1);

INSERT IGNORE INTO ticket (id, ticket_no, title, description, reporter_id, location_id, location_text, category_id, urgency, status, safety_flag, source, ai_confidence, ai_signals, assignee_id, created_at, updated_at, assigned_at, resolved_at, closed_at, satisfaction, feedback) VALUES
(1, 'WO-20261217-0001', '图书馆三楼东侧洗手间 · 给排水故障',
 '图书馆三楼东侧洗手间的洗手台下面一直在漏水，地上已经积了一片水，有同学经过差点滑倒，麻烦尽快来处理。',
 2, 3, '图书馆三楼东侧洗手间', 1, 'HIGH', 'PENDING_DISPATCH', 1, 'TEXT', 95,
 '分类依据：命中“洗手台、漏水、积水”；地点依据：匹配到“图书馆三楼东侧洗手间”；安全提醒：命中“漏水、积水、滑倒”，已提升紧急程度',
 NULL, DATE_SUB(NOW(), INTERVAL 22 MINUTE), DATE_SUB(NOW(), INTERVAL 22 MINUTE), NULL, NULL, NULL, NULL, NULL),
(2, 'WO-20261217-0002', '第一教学楼203教室 · 用电照明故障',
 '第一教学楼203教室靠窗的两盏灯一直闪，晚自习的时候有点晃眼，其他灯正常，麻烦来看看。',
 2, 5, '第一教学楼203教室', 2, 'NORMAL', 'PENDING_DISPATCH', 0, 'TEXT', 85,
 '分类依据：命中“灯、闪烁”；地点依据：匹配到“第一教学楼203教室”',
 NULL, DATE_SUB(NOW(), INTERVAL 47 MINUTE), DATE_SUB(NOW(), INTERVAL 47 MINUTE), NULL, NULL, NULL, NULL, NULL),
(3, 'WO-20261217-0003', '学生公寓3号楼412室 · 门窗锁具故障',
 '学生公寓3号楼412室的房门锁拧不动，钥匙插进去转半圈就卡住了，室友现在只能从里面开门。',
 2, 13, '学生公寓3号楼412室', 3, 'NORMAL', 'PENDING_DISPATCH', 0, 'TEXT', 85,
 '分类依据：命中“门锁、房门”；地点依据：匹配到“学生公寓3号楼412室”',
 NULL, DATE_SUB(NOW(), INTERVAL 95 MINUTE), DATE_SUB(NOW(), INTERVAL 95 MINUTE), NULL, NULL, NULL, NULL, NULL),
(4, 'WO-20261217-0004', '实验楼401实验室 · 用电照明故障',
 '实验楼401实验室靠墙的插座冒烟，还闻到一股焦味，我们已经停止使用那个插座，请尽快来处理。',
 2, 10, '实验楼401实验室', 2, 'CRITICAL', 'PROCESSING', 1, 'TEXT', 95,
 '分类依据：命中“插座、冒烟、焦味”；地点依据：匹配到“实验楼401实验室”；安全升级：命中“冒烟”，建议按紧急处理',
 3, DATE_SUB(NOW(), INTERVAL 75 MINUTE), DATE_SUB(NOW(), INTERVAL 27 MINUTE), DATE_SUB(NOW(), INTERVAL 68 MINUTE), NULL, NULL, NULL, NULL),
(5, 'WO-20261217-0005', '第一食堂二楼餐厅 · 给排水故障',
 '第一食堂二楼餐厅洗碗池的水管堵住了，废水已经漫到地面，走路很容易滑倒，请尽快处理。',
 2, 14, '第一食堂二楼餐厅', 1, 'HIGH', 'PROCESSING', 1, 'TEXT', 95,
 '分类依据：命中“水管、堵住、滑倒”；地点依据：匹配到“第一食堂二楼餐厅”；安全提醒：命中“漫水、滑倒”，已提升紧急程度',
 3, DATE_SUB(NOW(), INTERVAL 130 MINUTE), DATE_SUB(NOW(), INTERVAL 40 MINUTE), DATE_SUB(NOW(), INTERVAL 120 MINUTE), NULL, NULL, NULL, NULL),
(6, 'WO-20261217-0006', '第二教学楼305教室 · 空调通风故障',
 '第二教学楼305教室的空调开着但吹出来的是热风，调到制冷也没有反应，下午有考试，麻烦来看下。',
 2, 7, '第二教学楼305教室', 4, 'NORMAL', 'PROCESSING', 0, 'TEXT', 85,
 '分类依据：命中“空调、制冷”；地点依据：匹配到“第二教学楼305教室”',
 4, DATE_SUB(NOW(), INTERVAL 55 MINUTE), DATE_SUB(NOW(), INTERVAL 20 MINUTE), DATE_SUB(NOW(), INTERVAL 45 MINUTE), NULL, NULL, NULL, NULL),
(7, 'WO-20261217-0007', '艺术楼302画室 · 门窗锁具故障',
 '艺术楼302画室的门把手松了，轻轻一拉就晃，门也关不严实，画室里放着很多画具，麻烦修一下。',
 2, 16, '艺术楼302画室', 3, 'NORMAL', 'PENDING_ACCEPTANCE', 0, 'TEXT', 90,
 '分类依据：命中“门把、把手、松动”；地点依据：匹配到“艺术楼302画室”',
 4, DATE_SUB(NOW(), INTERVAL 300 MINUTE), DATE_SUB(NOW(), INTERVAL 35 MINUTE), DATE_SUB(NOW(), INTERVAL 290 MINUTE), DATE_SUB(NOW(), INTERVAL 35 MINUTE), NULL, NULL, NULL),
(8, 'WO-20261217-0008', '综合楼报告厅 · 弱电多媒体故障',
 '综合楼报告厅的投影仪打开后一直显示无信号，换了输入源也不行，下午有讲座，比较着急，请尽快检查。',
 2, 17, '综合楼报告厅', 5, 'HIGH', 'PENDING_ACCEPTANCE', 0, 'TEXT', 95,
 '分类依据：命中“投影仪、无信号”；地点依据：匹配到“综合楼报告厅”；口语判断：出现“尽快”，已提升紧急程度',
 5, DATE_SUB(NOW(), INTERVAL 420 MINUTE), DATE_SUB(NOW(), INTERVAL 80 MINUTE), DATE_SUB(NOW(), INTERVAL 405 MINUTE), DATE_SUB(NOW(), INTERVAL 80 MINUTE), NULL, NULL, NULL),
(9, 'WO-20261217-0009', '图书馆二楼自习区 · 空调通风故障',
 '图书馆二楼自习区的吊扇开到三档还是转得很慢，并且一直有吱呀吱呀的声音，影响大家自习。',
 2, 2, '图书馆二楼自习区', 4, 'NORMAL', 'CLOSED', 0, 'TEXT', 85,
 '分类依据：命中“吊扇、异响”；地点依据：匹配到“图书馆二楼自习区”',
 4, DATE_SUB(NOW(), INTERVAL 1500 MINUTE), DATE_SUB(NOW(), INTERVAL 450 MINUTE), DATE_SUB(NOW(), INTERVAL 1490 MINUTE), DATE_SUB(NOW(), INTERVAL 480 MINUTE), DATE_SUB(NOW(), INTERVAL 450 MINUTE), 5, '师傅把吊扇修好了，声音也小了，图书馆学习舒服多了。'),
(10, 'WO-20261217-0010', '学生公寓3号楼一楼水房 · 给排水故障',
 '学生公寓3号楼一楼水房的热水龙头关不紧，一直在滴水，地上总是湿的。',
 2, 12, '学生公寓3号楼一楼水房', 1, 'NORMAL', 'CLOSED', 0, 'TEXT', 85,
 '分类依据：命中“水龙头、滴水”；地点依据：匹配到“学生公寓3号楼一楼水房”',
 3, DATE_SUB(NOW(), INTERVAL 2880 MINUTE), DATE_SUB(NOW(), INTERVAL 2780 MINUTE), DATE_SUB(NOW(), INTERVAL 2860 MINUTE), DATE_SUB(NOW(), INTERVAL 2800 MINUTE), DATE_SUB(NOW(), INTERVAL 2780 MINUTE), 4, '水龙头修好了，地面积水也清理了，谢谢。'),
(11, 'WO-20261217-0011', '第一教学楼203教室 · 弱电多媒体故障',
 '第一教学楼203教室的多媒体讲台电脑开机后屏幕一直蓝屏，重启两次也没用，老师没办法放课件。',
 2, 5, '第一教学楼203教室', 5, 'NORMAL', 'CLOSED', 0, 'TEXT', 85,
 '分类依据：命中“电脑、屏幕、蓝屏”；地点依据：匹配到“第一教学楼203教室”',
 5, DATE_SUB(NOW(), INTERVAL 4320 MINUTE), DATE_SUB(NOW(), INTERVAL 4220 MINUTE), DATE_SUB(NOW(), INTERVAL 4300 MINUTE), DATE_SUB(NOW(), INTERVAL 4250 MINUTE), DATE_SUB(NOW(), INTERVAL 4220 MINUTE), 5, '当天就重装了系统，课件能正常放了，非常及时。'),
(12, 'WO-20261217-0012', '体育馆入口大厅 · 公共设施报修',
 '体育馆入口大厅的台阶边上有一块地砖翘起来了，晚上灯光暗的时候很容易绊倒人。',
 2, 15, '体育馆入口大厅', 6, 'HIGH', 'CLOSED', 1, 'TEXT', 90,
 '分类依据：命中“地砖、台阶”；地点依据：匹配到“体育馆入口大厅”；安全提醒：命中“地砖翘起”，已提升紧急程度',
 5, DATE_SUB(NOW(), INTERVAL 4600 MINUTE), DATE_SUB(NOW(), INTERVAL 4500 MINUTE), DATE_SUB(NOW(), INTERVAL 4585 MINUTE), DATE_SUB(NOW(), INTERVAL 4520 MINUTE), DATE_SUB(NOW(), INTERVAL 4500 MINUTE), 4, '已经重新铺平地砖，还放了警示牌，处理得不错。'),
(13, 'WO-20261217-0013', '图书馆四楼阅览室 · 弱电多媒体故障',
 '图书馆四楼阅览室的无线网一直连不上，显示已经连接但打不开网页，很多同学都在这里自习。',
 2, 4, '图书馆四楼阅览室', 5, 'NORMAL', 'CLOSED', 0, 'TEXT', 85,
 '分类依据：命中“无线网”；地点依据：匹配到“图书馆四楼阅览室”',
 5, DATE_SUB(NOW(), INTERVAL 7200 MINUTE), DATE_SUB(NOW(), INTERVAL 7000 MINUTE), DATE_SUB(NOW(), INTERVAL 7180 MINUTE), DATE_SUB(NOW(), INTERVAL 7020 MINUTE), DATE_SUB(NOW(), INTERVAL 7000 MINUTE), 4, '加了信号设备，现在网速正常了。'),
(14, 'WO-20261217-0014', '第三教学楼101阶梯教室 · 用电照明故障',
 '第三教学楼101阶梯教室中间一排的日光灯不亮，黑板前有点暗，晚上上课看不清。',
 2, 9, '第三教学楼101阶梯教室', 2, 'NORMAL', 'CLOSED', 0, 'TEXT', 85,
 '分类依据：命中“日光灯、不亮”；地点依据：匹配到“第三教学楼101阶梯教室”',
 3, DATE_SUB(NOW(), INTERVAL 5760 MINUTE), DATE_SUB(NOW(), INTERVAL 5600 MINUTE), DATE_SUB(NOW(), INTERVAL 5740 MINUTE), DATE_SUB(NOW(), INTERVAL 5640 MINUTE), DATE_SUB(NOW(), INTERVAL 5600 MINUTE), 5, '灯管换好了，黑板前也够亮了，谢谢师傅。');

INSERT IGNORE INTO ticket_event (id, ticket_id, actor_id, event_type, content, created_at) VALUES
(1, 1, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“给排水故障”', DATE_SUB(NOW(), INTERVAL 22 MINUTE)),
(2, 2, 2, 'CREATED', '提交文字报修，归入“用电照明故障”', DATE_SUB(NOW(), INTERVAL 47 MINUTE)),
(3, 3, 2, 'CREATED', '提交文字报修，归入“门窗锁具故障”', DATE_SUB(NOW(), INTERVAL 95 MINUTE)),
(4, 4, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“用电照明故障”', DATE_SUB(NOW(), INTERVAL 75 MINUTE)),
(5, 4, 1, 'ASSIGNED', '林晓岚将工单派给周海峰；派单备注：插座冒烟，请优先断电排查', DATE_SUB(NOW(), INTERVAL 68 MINUTE)),
(6, 4, 3, 'PROGRESS', '已到达实验楼401，先断开该区域电源并确认插座已停止使用，正在更换烧蚀的插座面板。', DATE_SUB(NOW(), INTERVAL 27 MINUTE)),
(7, 5, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“给排水故障”', DATE_SUB(NOW(), INTERVAL 130 MINUTE)),
(8, 5, 1, 'ASSIGNED', '林晓岚将工单派给周海峰；派单备注：用餐高峰，地面积水请尽快处理', DATE_SUB(NOW(), INTERVAL 120 MINUTE)),
(9, 5, 3, 'PROGRESS', '已完成管道疏通，正在清理地面并放置“小心地滑”提示牌。', DATE_SUB(NOW(), INTERVAL 40 MINUTE)),
(10, 6, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“空调通风故障”', DATE_SUB(NOW(), INTERVAL 55 MINUTE)),
(11, 6, 1, 'ASSIGNED', '林晓岚将工单派给马向东', DATE_SUB(NOW(), INTERVAL 45 MINUTE)),
(12, 6, 4, 'PROGRESS', '已到第二教学楼305检查，初步判断为空调启动电容老化，正在更换。', DATE_SUB(NOW(), INTERVAL 20 MINUTE)),
(13, 7, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“门窗锁具故障”', DATE_SUB(NOW(), INTERVAL 300 MINUTE)),
(14, 7, 1, 'ASSIGNED', '林晓岚将工单派给马向东', DATE_SUB(NOW(), INTERVAL 290 MINUTE)),
(15, 7, 4, 'PROGRESS', '已到艺术楼302更换门把手并紧固螺丝，已测试开合正常。', DATE_SUB(NOW(), INTERVAL 120 MINUTE)),
(16, 7, 4, 'RESOLVED', '已更换门把手并调试正常，请验收。', DATE_SUB(NOW(), INTERVAL 35 MINUTE)),
(17, 8, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“弱电多媒体故障”', DATE_SUB(NOW(), INTERVAL 420 MINUTE)),
(18, 8, 1, 'ASSIGNED', '林晓岚将工单派给何静；派单备注：下午有讲座，请优先处理', DATE_SUB(NOW(), INTERVAL 405 MINUTE)),
(19, 8, 5, 'PROGRESS', '检查了投影仪和信号线，判断为高清线接口松动且吊装线缆接触不良，已重新接好。', DATE_SUB(NOW(), INTERVAL 140 MINUTE)),
(20, 8, 5, 'RESOLVED', '投影仪信号已恢复正常，已测试两种输入源，请验收。', DATE_SUB(NOW(), INTERVAL 80 MINUTE)),
(21, 9, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“空调通风故障”', DATE_SUB(NOW(), INTERVAL 1500 MINUTE)),
(22, 9, 1, 'ASSIGNED', '林晓岚将工单派给马向东', DATE_SUB(NOW(), INTERVAL 1490 MINUTE)),
(23, 9, 4, 'PROGRESS', '清洗扇叶并给电机加润滑油，测试各档位转速正常。', DATE_SUB(NOW(), INTERVAL 510 MINUTE)),
(24, 9, 4, 'RESOLVED', '吊扇已恢复正常，异响消除，请验收。', DATE_SUB(NOW(), INTERVAL 480 MINUTE)),
(25, 9, 2, 'ACCEPTED', '已验收，满意度 5 星：师傅把吊扇修好了，声音也小了，图书馆学习舒服多了。', DATE_SUB(NOW(), INTERVAL 450 MINUTE)),
(26, 10, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“给排水故障”', DATE_SUB(NOW(), INTERVAL 2880 MINUTE)),
(27, 10, 1, 'ASSIGNED', '林晓岚将工单派给周海峰', DATE_SUB(NOW(), INTERVAL 2860 MINUTE)),
(28, 10, 3, 'PROGRESS', '已更换老化的水龙头阀芯，试水不再滴水。', DATE_SUB(NOW(), INTERVAL 2830 MINUTE)),
(29, 10, 3, 'RESOLVED', '水龙头已修好，已清理地面积水。', DATE_SUB(NOW(), INTERVAL 2800 MINUTE)),
(30, 10, 2, 'ACCEPTED', '已验收，满意度 4 星：水龙头修好了，地面积水也清理了，谢谢。', DATE_SUB(NOW(), INTERVAL 2780 MINUTE)),
(31, 11, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“弱电多媒体故障”', DATE_SUB(NOW(), INTERVAL 4320 MINUTE)),
(32, 11, 1, 'ASSIGNED', '林晓岚将工单派给何静', DATE_SUB(NOW(), INTERVAL 4300 MINUTE)),
(33, 11, 5, 'PROGRESS', '检查发现系统盘空间耗尽导致反复蓝屏，正在备份资料并重装教学系统。', DATE_SUB(NOW(), INTERVAL 4270 MINUTE)),
(34, 11, 5, 'RESOLVED', '已重装多媒体系统并测试课件播放正常，请验收。', DATE_SUB(NOW(), INTERVAL 4250 MINUTE)),
(35, 11, 2, 'ACCEPTED', '已验收，满意度 5 星：当天就重装了系统，课件能正常放了，非常及时。', DATE_SUB(NOW(), INTERVAL 4220 MINUTE)),
(36, 12, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“公共设施报修”', DATE_SUB(NOW(), INTERVAL 4600 MINUTE)),
(37, 12, 1, 'ASSIGNED', '林晓岚将工单派给何静；派单备注：台阶处地砖翘起，请设置临时警示', DATE_SUB(NOW(), INTERVAL 4585 MINUTE)),
(38, 12, 5, 'PROGRESS', '已拆除翘起地砖，清理基层后重新铺贴并找平。', DATE_SUB(NOW(), INTERVAL 4540 MINUTE)),
(39, 12, 5, 'RESOLVED', '地砖已重新铺平，并在台阶处张贴警示标识，请验收。', DATE_SUB(NOW(), INTERVAL 4520 MINUTE)),
(40, 12, 2, 'ACCEPTED', '已验收，满意度 4 星：已经重新铺平地砖，还放了警示牌，处理得不错。', DATE_SUB(NOW(), INTERVAL 4500 MINUTE)),
(41, 13, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“弱电多媒体故障”', DATE_SUB(NOW(), INTERVAL 7200 MINUTE)),
(42, 13, 1, 'ASSIGNED', '林晓岚将工单派给何静', DATE_SUB(NOW(), INTERVAL 7180 MINUTE)),
(43, 13, 5, 'PROGRESS', '调整了楼层无线接入点位置并更换网线。', DATE_SUB(NOW(), INTERVAL 7100 MINUTE)),
(44, 13, 5, 'RESOLVED', '已调整阅览室无线接入点，信号已恢复稳定。', DATE_SUB(NOW(), INTERVAL 7020 MINUTE)),
(45, 13, 2, 'ACCEPTED', '已验收，满意度 4 星：加了信号设备，现在网速正常了。', DATE_SUB(NOW(), INTERVAL 7000 MINUTE)),
(46, 14, 2, 'CREATED', '通过文字提交报修，AI 初步整理为“用电照明故障”', DATE_SUB(NOW(), INTERVAL 5760 MINUTE)),
(47, 14, 1, 'ASSIGNED', '林晓岚将工单派给周海峰', DATE_SUB(NOW(), INTERVAL 5740 MINUTE)),
(48, 14, 3, 'PROGRESS', '已更换不亮的日光灯管及启辉器，正在测试。', DATE_SUB(NOW(), INTERVAL 5700 MINUTE)),
(49, 14, 3, 'RESOLVED', '已更换日光灯管，教室照明恢复正常。', DATE_SUB(NOW(), INTERVAL 5640 MINUTE)),
(50, 14, 2, 'ACCEPTED', '已验收，满意度 5 星：灯管换好了，黑板前也够亮了，谢谢师傅。', DATE_SUB(NOW(), INTERVAL 5600 MINUTE));
