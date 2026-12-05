-- 企业级内部 MCP 管理平台 · MySQL 8.0 完整表结构 (Spec v2.2)

CREATE TABLE IF NOT EXISTS `wf_process_def` (
  `id` VARCHAR(64) NOT NULL,
  `process_key` VARCHAR(100) NOT NULL,
  `name` VARCHAR(200) NOT NULL,
  `description` VARCHAR(500) DEFAULT '',
  `scope_type` ENUM('GLOBAL', 'ORG', 'CATEGORY', 'USER') NOT NULL DEFAULT 'GLOBAL',
  `scope_id` VARCHAR(64) NOT NULL DEFAULT 'ALL',
  `scope_label` VARCHAR(120) NOT NULL DEFAULT '平台全局',
  `trigger_event` ENUM('MCP_CREATE_PUBLISH', 'MCP_CHANGE', 'MCP_SUBSCRIBE') NOT NULL DEFAULT 'MCP_CREATE_PUBLISH',
  `version` INT NOT NULL DEFAULT 1,
  `is_default` TINYINT(1) NOT NULL DEFAULT 0,
  `status` ENUM('DRAFT', 'ACTIVE', 'ARCHIVED') NOT NULL DEFAULT 'DRAFT',
  `chain_preview` VARCHAR(500) DEFAULT '',
  `bpmn_xml` LONGTEXT NOT NULL,
  `created_by` VARCHAR(64) NOT NULL,
  `created_by_name` VARCHAR(64) NOT NULL,
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  INDEX `idx_scope_trigger_status` (`scope_type`, `scope_id`, `trigger_event`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wf_process_instance` (
  `instance_id` VARCHAR(64) NOT NULL,
  `order_no` VARCHAR(64) NOT NULL,
  `mcp_code` VARCHAR(64) NOT NULL,
  `process_def_id` VARCHAR(64) NOT NULL,
  `process_name` VARCHAR(200) NOT NULL,
  `process_version` INT NOT NULL DEFAULT 1,
  `bpmn_xml_snapshot` LONGTEXT NOT NULL,
  `current_node_ids` JSON NOT NULL,
  `completed_node_ids` JSON NOT NULL,
  `rejected_node_ids` JSON NOT NULL,
  `context_json` JSON NOT NULL,
  `status` ENUM('RUNNING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'RUNNING',
  `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `ended_at` DATETIME NULL DEFAULT NULL,
  PRIMARY KEY (`instance_id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  INDEX `idx_mcp_code` (`mcp_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wf_task_log` (
  `task_id` VARCHAR(64) NOT NULL,
  `instance_id` VARCHAR(64) NOT NULL,
  `order_no` VARCHAR(64) NOT NULL,
  `node_id` VARCHAR(100) NOT NULL,
  `node_name` VARCHAR(200) NOT NULL,
  `node_type` VARCHAR(40) NOT NULL,
  `assignee_id` VARCHAR(64) DEFAULT NULL,
  `assignee_name` VARCHAR(100) DEFAULT NULL,
  `decision` ENUM('APPROVE', 'REJECT', 'AUTO_PASS', 'AUTO_FAIL') NOT NULL,
  `comment` VARCHAR(500) DEFAULT '',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`task_id`),
  INDEX `idx_order_no` (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `mcp_service` (
  `mcp_code` VARCHAR(64) NOT NULL,
  `app_code` VARCHAR(64) NOT NULL,
  `org_name` VARCHAR(120) NOT NULL,
  `name_en` VARCHAR(120) NOT NULL,
  `name_cn` VARCHAR(200) NOT NULL,
  `invoke_mode` VARCHAR(20) NOT NULL DEFAULT 'REMOTE',
  `transport_json` TEXT,
  `auth_mode` VARCHAR(64) DEFAULT 'OAUTH21_OR_BEARER',
  `identity_mode` VARCHAR(64) DEFAULT 'OBO_TOKEN_EXCHANGE',
  `category_id` VARCHAR(40) DEFAULT 'ai',
  `category_name` VARCHAR(80) DEFAULT 'AI 智能与大模型',
  `tags_json` TEXT,
  `featured` TINYINT(1) DEFAULT 0,
  `health` VARCHAR(20) DEFAULT 'HEALTHY',
  `status` VARCHAR(30) DEFAULT 'PUBLISHED',
  `market_status` VARCHAR(30) DEFAULT 'LISTED',
  `trial_enabled` TINYINT(1) DEFAULT 1,
  `trial_hours` INT DEFAULT 2,
  `trial_quota` INT DEFAULT 25,
  `endpoint` VARCHAR(300) DEFAULT '',
  `timeout_ms` INT DEFAULT 15000,
  `max_qps` INT DEFAULT 300,
  `icon_text` VARCHAR(16) DEFAULT 'M',
  `icon_bg` VARCHAR(24) DEFAULT '#DBEAFE',
  `icon_color` VARCHAR(24) DEFAULT '#1D4ED8',
  `summary` TEXT,
  `usage_md` TEXT,
  `tools_json` LONGTEXT,
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`mcp_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `mcp_order` (
  `order_no` VARCHAR(64) NOT NULL,
  `order_type` VARCHAR(40) NOT NULL,
  `title` VARCHAR(255) NOT NULL,
  `mcp_code` VARCHAR(64) NOT NULL,
  `app_code` VARCHAR(64) DEFAULT NULL,
  `applicant_id` VARCHAR(64) NOT NULL,
  `applicant_name` VARCHAR(100) NOT NULL,
  `org_code` VARCHAR(32) DEFAULT '00601',
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  `reason` VARCHAR(500) DEFAULT NULL,
  `comment` VARCHAR(500) DEFAULT NULL,
  `allowed_tools_json` TEXT,
  `impacted_apps_json` TEXT,
  `probe_report_json` TEXT,
  `created_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `mcp_subscription` (
  `id` VARCHAR(64) NOT NULL,
  `mcp_code` VARCHAR(64) NOT NULL,
  `grant_type` VARCHAR(20) NOT NULL,
  `app_code` VARCHAR(64) DEFAULT NULL,
  `app_name` VARCHAR(120) NOT NULL,
  `user_id` VARCHAR(64) NOT NULL,
  `allowed_tools_json` TEXT,
  `token` VARCHAR(128) NOT NULL,
  `grace_old_token` VARCHAR(128) DEFAULT NULL,
  `remaining_quota` INT DEFAULT NULL,
  `total_quota` INT DEFAULT NULL,
  `expire_at` VARCHAR(64) NOT NULL,
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `mcp_audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `trace_id` VARCHAR(64) NOT NULL,
  `message_id` VARCHAR(64) NOT NULL,
  `time` VARCHAR(32) NOT NULL,
  `mcp_code` VARCHAR(64) NOT NULL,
  `mcp_name` VARCHAR(200) NOT NULL,
  `tool_name` VARCHAR(120) NOT NULL,
  `caller` VARCHAR(120) NOT NULL,
  `agent` VARCHAR(120) NOT NULL,
  `latency_ms` INT NOT NULL DEFAULT 0,
  `status` VARCHAR(40) NOT NULL,
  `req_summary` TEXT,
  `resp_summary` TEXT,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
