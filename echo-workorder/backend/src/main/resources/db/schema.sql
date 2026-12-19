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
