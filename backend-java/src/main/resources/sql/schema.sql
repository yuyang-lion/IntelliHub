-- 企业级内部 MCP 管理平台 · MySQL 8.0 完整表结构 (Spec v2.2)

CREATE TABLE IF NOT EXISTS `wf_process_def` (
  `id` VARCHAR(64) NOT NULL,
  `process_key` VARCHAR(100) NOT NULL,
  `name` VARCHAR(200) NOT NULL,
  `description` VARCHAR(500) DEFAULT '',
  `scope_type` ENUM('GLOBAL', 'ORG', 'CATEGORY', 'USER') NOT NULL DEFAULT 'GLOBAL',
  `scope_id` VARCHAR(64) NOT NULL DEFAULT 'ALL',
  `scope_label` VARCHAR(120) NOT NULL DEFAULT '平台全局',
  `trigger_event` VARCHAR(64) NOT NULL DEFAULT 'MCP_CREATE_PUBLISH',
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
  `decision` VARCHAR(32) NOT NULL,
  `comment` TEXT,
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
  `artifact_json` TEXT,
  `source_type` VARCHAR(24) DEFAULT 'NATIVE',
  `wrapper_config_json` LONGTEXT,
  `version` VARCHAR(32) DEFAULT 'v1.0.0',
  `active_version` VARCHAR(32) DEFAULT 'v1.0.0',
  `draft_version` VARCHAR(32) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `published_at` VARCHAR(32) DEFAULT '',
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
  `comment` TEXT,
  `allowed_tools_json` TEXT,
  `impacted_apps_json` TEXT,
  `probe_report_json` TEXT,
  `created_at` VARCHAR(32) NOT NULL,
  `security_level` VARCHAR(32) DEFAULT 'PUBLIC',
  `read_user_ids_json` TEXT,
  `flow_status` VARCHAR(32) DEFAULT 'RUNNING',
  `first_node_approved` TINYINT(1) NOT NULL DEFAULT 0,
  `ended_at` VARCHAR(32) DEFAULT NULL,
  `transferred_to_id` VARCHAR(64) DEFAULT NULL,
  `transferred_to_name` VARCHAR(100) DEFAULT NULL,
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
  `grace_expire_at` VARCHAR(64) DEFAULT NULL,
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

-- ===================== IAM & 组织应用表 =====================

CREATE TABLE IF NOT EXISTS `iam_org_unit` (
  `org_id` VARCHAR(64) NOT NULL,
  `parent_id` VARCHAR(64) DEFAULT '',
  `org_code` VARCHAR(64) NOT NULL,
  `org_name` VARCHAR(160) NOT NULL,
  `org_path` VARCHAR(255) NOT NULL,
  `type` VARCHAR(32) NOT NULL DEFAULT 'TEAM',
  `leader` VARCHAR(100) DEFAULT '',
  `member_count` INT NOT NULL DEFAULT 0,
  `source` VARCHAR(64) DEFAULT 'OA主数据',
  `last_sync` VARCHAR(32) DEFAULT '',
  `linked_service_orgs_json` TEXT,
  PRIMARY KEY (`org_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_service_org` (
  `org_code` VARCHAR(64) NOT NULL,
  `org_name` VARCHAR(160) NOT NULL,
  `dept_code` VARCHAR(32) DEFAULT '',
  `dept_name` VARCHAR(120) DEFAULT '',
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_app` (
  `app_code` VARCHAR(64) NOT NULL,
  `org_code` VARCHAR(64) NOT NULL,
  `app_name` VARCHAR(160) NOT NULL,
  `gateway` VARCHAR(160) DEFAULT '',
  `max_qps` INT NOT NULL DEFAULT 300,
  `timeout_ms` INT NOT NULL DEFAULT 15000,
  `key_admin` VARCHAR(120) DEFAULT '',
  `status` VARCHAR(32) NOT NULL DEFAULT 'CREATED',
  `api_key` VARCHAR(128) DEFAULT NULL,
  `grace_old_key` VARCHAR(128) DEFAULT NULL,
  `grace_expire_at` VARCHAR(64) DEFAULT NULL,
  `custom_grace_hours` INT DEFAULT NULL,
  PRIMARY KEY (`app_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_user` (
  `user_id` VARCHAR(64) NOT NULL,
  `emp_no` VARCHAR(64) NOT NULL,
  `name` VARCHAR(100) NOT NULL,
  `phone_masked` VARCHAR(32) DEFAULT '',
  `email` VARCHAR(160) DEFAULT '',
  `org_id` VARCHAR(64) DEFAULT '',
  `org_name` VARCHAR(160) DEFAULT '',
  `master4a_id` VARCHAR(100) DEFAULT '',
  `sub_account` VARCHAR(100) DEFAULT '',
  `roles_json` TEXT,
  `expire_at` VARCHAR(32) DEFAULT '',
  `days_left` INT NOT NULL DEFAULT 365,
  `status` VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
  `builtin` TINYINT(1) NOT NULL DEFAULT 0,
  `password` VARCHAR(255) DEFAULT NULL,
  `must_change_password` TINYINT(1) NOT NULL DEFAULT 0,
  `failed_login_attempts` INT NOT NULL DEFAULT 0,
  `locked_until` BIGINT DEFAULT NULL,
  `pat_token` VARCHAR(128) DEFAULT NULL,
  `pat_grace_old_token` VARCHAR(128) DEFAULT NULL,
  `pat_grace_expire_at` VARCHAR(64) DEFAULT NULL,
  `pat_status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_role` (
  `role_code` VARCHAR(64) NOT NULL,
  `role_name` VARCHAR(120) NOT NULL,
  `data_scope` VARCHAR(32) NOT NULL DEFAULT 'SERVICE_ORG',
  `builtin` TINYINT(1) NOT NULL DEFAULT 0,
  `description` VARCHAR(500) DEFAULT '',
  `permissions_json` TEXT,
  PRIMARY KEY (`role_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_permission_menu` (
  `perm_code` VARCHAR(32) NOT NULL,
  `menu_name` VARCHAR(120) NOT NULL,
  `group_code` VARCHAR(32) NOT NULL,
  `group_name` VARCHAR(120) NOT NULL,
  `menu_type` VARCHAR(16) NOT NULL DEFAULT 'CONSOLE',
  `route_path` VARCHAR(200) DEFAULT '',
  `icon` VARCHAR(32) DEFAULT '',
  `dot_color` VARCHAR(24) DEFAULT '#38bdf8',
  `sort_order` INT NOT NULL DEFAULT 0,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `description` VARCHAR(300) DEFAULT '',
  PRIMARY KEY (`perm_code`),
  INDEX `idx_perm_menu_group_sort` (`menu_type`, `group_code`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_sod_rule` (
  `id` VARCHAR(32) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `description` VARCHAR(500) DEFAULT '',
  `rule_type` VARCHAR(32) NOT NULL DEFAULT 'ROLE_CONFLICT',
  `left_roles_json` TEXT,
  `right_roles_json` TEXT,
  `action` VARCHAR(32) NOT NULL DEFAULT 'BLOCK',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `builtin` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_auth_provider` (
  `id` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `protocol` VARCHAR(120) DEFAULT '',
  `issuer_url` VARCHAR(300) DEFAULT '',
  `client_id` VARCHAR(120) DEFAULT '',
  `client_secret_enc` TEXT,
  `callback_url` VARCHAR(300) DEFAULT '',
  `attr_mapping_json` TEXT,
  `web_login_enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `builtin` TINYINT(1) NOT NULL DEFAULT 0,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `is_primary` TINYINT(1) NOT NULL DEFAULT 0,
  `last_test` VARCHAR(120) DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_gateway_auth_config` (
  `config_key` VARCHAR(64) NOT NULL,
  `config_json` LONGTEXT NOT NULL,
  PRIMARY KEY (`config_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_session` (
  `session_id` VARCHAR(64) NOT NULL,
  `user_id` VARCHAR(64) NOT NULL,
  `user_name` VARCHAR(120) NOT NULL,
  `login_type` VARCHAR(80) DEFAULT '',
  `ip` VARCHAR(64) DEFAULT '',
  `device` VARCHAR(160) DEFAULT '',
  `last_active_at` VARCHAR(64) DEFAULT '',
  `expires_at` BIGINT DEFAULT NULL,
  `revoked` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `iam_oidc_state` (
  `state_id` VARCHAR(96) NOT NULL,
  `record_type` VARCHAR(16) NOT NULL DEFAULT 'OIDC_STATE',
  `provider_id` VARCHAR(64) NOT NULL,
  `code_verifier` VARCHAR(128) DEFAULT '',
  `nonce` VARCHAR(96) DEFAULT '',
  `redirect_after` VARCHAR(300) DEFAULT '',
  `payload_json` TEXT,
  `expires_at` BIGINT NOT NULL,
  `consumed` TINYINT(1) NOT NULL DEFAULT 0,
  PRIMARY KEY (`state_id`),
  INDEX `idx_oidc_state_exp` (`expires_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 存量 API 与网络治理表 =====================

CREATE TABLE IF NOT EXISTS `api_data_source` (
  `source_id` VARCHAR(64) NOT NULL,
  `source_name` VARCHAR(160) NOT NULL,
  `source_type` VARCHAR(32) NOT NULL DEFAULT 'OPENAPI',
  `base_url` VARCHAR(300) NOT NULL,
  `auth_type` VARCHAR(32) NOT NULL DEFAULT 'NONE',
  `auth_header_name` VARCHAR(80) DEFAULT 'Authorization',
  `auth_secret_enc` TEXT,
  `openapi_url` VARCHAR(300) DEFAULT '',
  `health_status` VARCHAR(32) DEFAULT 'HEALTHY',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`source_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `legacy_api` (
  `api_code` VARCHAR(64) NOT NULL,
  `source_id` VARCHAR(64) DEFAULT 'src_amg',
  `version` VARCHAR(16) NOT NULL DEFAULT 'V1',
  `method` VARCHAR(16) NOT NULL DEFAULT 'POST',
  `path` VARCHAR(255) NOT NULL,
  `cn_name` VARCHAR(160) NOT NULL,
  `description` VARCHAR(500) DEFAULT '',
  `default_tool` VARCHAR(120) NOT NULL,
  `risk` VARCHAR(32) NOT NULL DEFAULT 'READ_ONLY',
  `input_schema_json` TEXT,
  `timeout_ms` INT DEFAULT 8000,
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`api_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `net_domain` (
  `id` VARCHAR(64) NOT NULL,
  `domain` VARCHAR(255) NOT NULL,
  `app_code` VARCHAR(64) NOT NULL,
  `app_name` VARCHAR(160) NOT NULL,
  `ip` VARCHAR(100) NOT NULL,
  `cert_type` VARCHAR(160) DEFAULT '',
  `algo` VARCHAR(64) DEFAULT 'RSA-2048',
  `days_left` INT NOT NULL DEFAULT 365,
  `expire_at` VARCHAR(32) DEFAULT '',
  `cert_mode` VARCHAR(32) DEFAULT 'PLATFORM_WILDCARD',
  `cert_pem` TEXT,
  `private_key_enc` TEXT,
  `issuer` VARCHAR(200) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `net_policy` (
  `policy_no` VARCHAR(64) NOT NULL,
  `org_name` VARCHAR(160) NOT NULL,
  `route` VARCHAR(300) NOT NULL,
  `port` VARCHAR(64) NOT NULL,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PENDING',
  `created_at` VARCHAR(32) NOT NULL,
  `system_name` VARCHAR(120) DEFAULT '',
  `target_pattern` VARCHAR(255) DEFAULT '',
  `match_type` VARCHAR(24) DEFAULT 'CIDR',
  `protocol` VARCHAR(24) DEFAULT 'HTTPS_ONLY',
  `allowed_ports` VARCHAR(64) DEFAULT '8443',
  `plane` VARCHAR(64) DEFAULT '内网',
  `reason` VARCHAR(500) DEFAULT '',
  `order_no` VARCHAR(64) DEFAULT '',
  `egress_rule_id` VARCHAR(64) DEFAULT '',
  `applicant_name` VARCHAR(80) DEFAULT '',
  PRIMARY KEY (`policy_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `net_egress_rule` (
  `id` VARCHAR(64) NOT NULL,
  `rule_name` VARCHAR(120) NOT NULL,
  `match_type` VARCHAR(24) NOT NULL DEFAULT 'EXACT_HOST',
  `target_pattern` VARCHAR(255) NOT NULL,
  `protocol` VARCHAR(24) NOT NULL DEFAULT 'HTTPS_ONLY',
  `allowed_ports` VARCHAR(128) NOT NULL DEFAULT '443,8443',
  `scope_app` VARCHAR(120) DEFAULT '',
  `source_ref` VARCHAR(64) DEFAULT 'MANUAL',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ENABLED',
  `remark` VARCHAR(500) DEFAULT '',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_egress_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== Skill 连接器资产表 =====================

CREATE TABLE IF NOT EXISTS `skill_asset` (
  `skill_code` VARCHAR(64) NOT NULL,
  `slug` VARCHAR(160) NOT NULL,
  `name_cn` VARCHAR(200) NOT NULL,
  `org_name` VARCHAR(160) DEFAULT '',
  `author` VARCHAR(80) DEFAULT '',
  `category_id` VARCHAR(40) DEFAULT 'dev',
  `category_name` VARCHAR(80) DEFAULT '',
  `version` VARCHAR(32) DEFAULT 'v1.0.0',
  `active_version` VARCHAR(32) DEFAULT 'v1.0.0',
  `draft_version` VARCHAR(32) DEFAULT '',
  `license` VARCHAR(80) DEFAULT 'Enterprise Internal',
  `official` TINYINT(1) NOT NULL DEFAULT 0,
  `featured` TINYINT(1) NOT NULL DEFAULT 0,
  `status` VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
  `market_status` VARCHAR(32) NOT NULL DEFAULT 'LISTED',
  `installs` INT NOT NULL DEFAULT 0,
  `stars` INT NOT NULL DEFAULT 0,
  `icon_text` VARCHAR(16) DEFAULT '技',
  `icon_bg` VARCHAR(24) DEFAULT '#EDE9FE',
  `icon_color` VARCHAR(24) DEFAULT '#6D28D9',
  `summary` TEXT,
  `trigger_desc` TEXT,
  `tags_json` TEXT,
  `compatible_agents_json` TEXT,
  `bound_mcps_json` TEXT,
  `security_scan_json` TEXT,
  `versions_json` TEXT,
  `files_json` LONGTEXT,
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `published_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`skill_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `asset_version` (
  `id` VARCHAR(64) NOT NULL,
  `asset_type` VARCHAR(16) NOT NULL,
  `asset_code` VARCHAR(64) NOT NULL,
  `version` VARCHAR(32) NOT NULL,
  `status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
  `changelog` TEXT,
  `snapshot_json` LONGTEXT NOT NULL,
  `order_no` VARCHAR(64) DEFAULT '',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  `published_at` VARCHAR(32) DEFAULT '',
  `offline_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_asset_ver` (`asset_type`, `asset_code`, `version`),
  INDEX `idx_asset_status` (`asset_type`, `asset_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `skill_install` (
  `skill_code` VARCHAR(64) NOT NULL,
  `slug` VARCHAR(160) NOT NULL,
  `name_cn` VARCHAR(200) NOT NULL,
  `version` VARCHAR(32) NOT NULL,
  `target_agent` VARCHAR(64) NOT NULL,
  `install_mode` VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
  `install_path` VARCHAR(255) NOT NULL,
  `installed_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`skill_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `skill_star` (
  `skill_code` VARCHAR(64) NOT NULL,
  `user_id` VARCHAR(64) NOT NULL DEFAULT 'u_zhangwei',
  `created_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`skill_code`, `user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 模型供应商与 API Key 配置表 (C09) =====================

CREATE TABLE IF NOT EXISTS `llm_model_config` (
  `id` VARCHAR(64) NOT NULL,
  `provider_id` VARCHAR(64) NOT NULL,
  `provider_name` VARCHAR(120) NOT NULL,
  `base_url` VARCHAR(300) NOT NULL,
  `api_key` VARCHAR(500) NOT NULL,
  `models_json` TEXT,
  `default_model` VARCHAR(120) DEFAULT '',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `last_test` VARCHAR(120) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 门户个人流程中心表 (P06, v2.3) =====================

CREATE TABLE IF NOT EXISTS `wf_cc_record` (
  `id` VARCHAR(64) NOT NULL,
  `order_no` VARCHAR(64) NOT NULL,
  `cc_from_id` VARCHAR(64) NOT NULL,
  `cc_from_name` VARCHAR(100) NOT NULL,
  `cc_to_id` VARCHAR(64) NOT NULL,
  `cc_to_name` VARCHAR(100) NOT NULL,
  `is_read` TINYINT(1) NOT NULL DEFAULT 0,
  `cc_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_cc_to` (`cc_to_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wf_approval_delegation` (
  `id` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `delegator_id` VARCHAR(64) NOT NULL,
  `delegator_name` VARCHAR(100) NOT NULL,
  `delegatee_id` VARCHAR(64) NOT NULL,
  `delegatee_name` VARCHAR(100) NOT NULL,
  `delegate_type` VARCHAR(20) NOT NULL DEFAULT 'ALL',
  `scope_types_json` TEXT,
  `start_at` VARCHAR(32) NOT NULL,
  `end_at` VARCHAR(32) NOT NULL,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `description` VARCHAR(255) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_delegator` (`delegator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 站内信与 Webhook 消息通知表 =====================

CREATE TABLE IF NOT EXISTS `sys_notification` (
  `id` VARCHAR(64) NOT NULL,
  `user_id` VARCHAR(64) NOT NULL,
  `title` VARCHAR(200) NOT NULL,
  `content` VARCHAR(500) NOT NULL,
  `category` VARCHAR(32) NOT NULL DEFAULT 'WORKFLOW',
  `related_order_no` VARCHAR(64) DEFAULT NULL,
  `is_read` TINYINT(1) NOT NULL DEFAULT 0,
  `webhook_status` VARCHAR(32) DEFAULT 'SKIPPED',
  `created_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_notify_user` (`user_id`, `is_read`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 系统操作与安全审计日志表（只读防篡改） =====================

CREATE TABLE IF NOT EXISTS `sys_audit_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `trace_id` VARCHAR(64) NOT NULL,
  `category` VARCHAR(24) NOT NULL DEFAULT 'OPERATION',
  `module` VARCHAR(32) NOT NULL DEFAULT 'SYSTEM',
  `action` VARCHAR(64) NOT NULL,
  `operator_id` VARCHAR(64) DEFAULT '',
  `operator_name` VARCHAR(100) DEFAULT '',
  `operator_4a` VARCHAR(100) DEFAULT '',
  `target_type` VARCHAR(48) DEFAULT '',
  `target_id` VARCHAR(128) DEFAULT '',
  `target_name` VARCHAR(200) DEFAULT '',
  `summary` VARCHAR(500) DEFAULT '',
  `before_snapshot` TEXT,
  `after_snapshot` TEXT,
  `client_ip` VARCHAR(64) DEFAULT '',
  `user_agent` VARCHAR(200) DEFAULT '',
  `http_method` VARCHAR(12) DEFAULT '',
  `request_path` VARCHAR(255) DEFAULT '',
  `risk_level` VARCHAR(16) NOT NULL DEFAULT 'LOW',
  `result` VARCHAR(24) NOT NULL DEFAULT 'SUCCESS',
  `error_msg` VARCHAR(500) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_sys_audit_cat_time` (`category`, `created_at`),
  INDEX `idx_sys_audit_module` (`module`),
  INDEX `idx_sys_audit_operator` (`operator_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 能力分类字典表（MCP / Skill 可维护分类） =====================

CREATE TABLE IF NOT EXISTS `sys_category` (
  `id` VARCHAR(64) NOT NULL,
  `scope` VARCHAR(16) NOT NULL DEFAULT 'MCP',
  `code` VARCHAR(32) DEFAULT '',
  `name` VARCHAR(100) NOT NULL,
  `sort_order` INT NOT NULL DEFAULT 0,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  INDEX `idx_cat_scope_sort` (`scope`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== 接入客户端配置表（Skill / MCP 目标客户端动态管理） =====================

CREATE TABLE IF NOT EXISTS `sys_target_client` (
  `client_code` VARCHAR(64) NOT NULL,
  `name` VARCHAR(120) NOT NULL,
  `client_type` VARCHAR(32) NOT NULL DEFAULT 'IDE',
  `supports_skill` TINYINT(1) NOT NULL DEFAULT 1,
  `supports_mcp` TINYINT(1) NOT NULL DEFAULT 1,
  `global_path` VARCHAR(200) DEFAULT '',
  `project_path` VARCHAR(200) DEFAULT '',
  `mcp_config_hint` VARCHAR(300) DEFAULT '',
  `cli_template` TEXT,
  `recommended` TINYINT(1) NOT NULL DEFAULT 0,
  `builtin` TINYINT(1) NOT NULL DEFAULT 0,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `sort_order` INT NOT NULL DEFAULT 100,
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`client_code`),
  INDEX `idx_target_client_sort` (`enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- ===================== CLI 管理平台（35 ~ 39 表：资产 / 护栏 / 凭据 / 审计 / 安装台账） =====================

CREATE TABLE IF NOT EXISTS `cli_asset` (
  `cli_code` VARCHAR(64) NOT NULL,
  `command_name` VARCHAR(64) NOT NULL,
  `name_cn` VARCHAR(160) NOT NULL,
  `org_name` VARCHAR(120) DEFAULT '',
  `category_id` VARCHAR(64) DEFAULT 'dev',
  `category_name` VARCHAR(80) DEFAULT '',
  `source_origin` VARCHAR(24) NOT NULL DEFAULT 'INTERNAL',
  `install_type` VARCHAR(24) NOT NULL DEFAULT 'ARTIFACT',
  `exec_mode` VARCHAR(24) NOT NULL DEFAULT 'HYBRID',
  `version` VARCHAR(32) NOT NULL DEFAULT 'v1.0.0',
  `active_version` VARCHAR(32) DEFAULT '',
  `draft_version` VARCHAR(32) DEFAULT '',
  `min_supported_version` VARCHAR(32) DEFAULT '',
  `upgrade_policy` VARCHAR(24) NOT NULL DEFAULT 'RECOMMENDED',
  `recalled_versions_json` TEXT,
  `status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
  `market_status` VARCHAR(24) NOT NULL DEFAULT 'UNLISTED',
  `icon_text` VARCHAR(12) DEFAULT 'C',
  `icon_bg` VARCHAR(24) DEFAULT '#D1FAE5',
  `icon_color` VARCHAR(24) DEFAULT '#047857',
  `summary` VARCHAR(500) DEFAULT '',
  `install_matrix_json` TEXT,
  `linked_skill_code` VARCHAR(64) DEFAULT '',
  `linked_mcp_code` VARCHAR(64) DEFAULT '',
  `security_scan_json` TEXT,
  `installs` INT NOT NULL DEFAULT 0,
  `stars` INT NOT NULL DEFAULT 0,
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  `published_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`cli_code`),
  UNIQUE KEY `uk_cli_command_name` (`command_name`),
  INDEX `idx_cli_market` (`status`, `market_status`, `source_origin`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `cli_command_policy` (
  `id` VARCHAR(64) NOT NULL,
  `cli_code` VARCHAR(64) NOT NULL,
  `subcommand` VARCHAR(160) NOT NULL,
  `description` VARCHAR(300) DEFAULT '',
  `args_schema_json` TEXT,
  `example_cmd` VARCHAR(400) DEFAULT '',
  `risk_level` VARCHAR(24) NOT NULL DEFAULT 'READ_ONLY',
  `denied_arg_regex` VARCHAR(400) DEFAULT '',
  `expose_as_mcp` TINYINT(1) NOT NULL DEFAULT 0,
  `mcp_tool_name` VARCHAR(120) DEFAULT '',
  `sort_order` INT NOT NULL DEFAULT 100,
  PRIMARY KEY (`id`),
  INDEX `idx_cli_cmd_code` (`cli_code`, `risk_level`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `cli_credential_binding` (
  `id` VARCHAR(64) NOT NULL,
  `cli_code` VARCHAR(64) NOT NULL,
  `env_var_name` VARCHAR(80) NOT NULL,
  `cred_source` VARCHAR(32) NOT NULL DEFAULT 'PLATFORM_VAULT',
  `secret_enc` TEXT,
  `ticket_ttl_sec` INT NOT NULL DEFAULT 60,
  `mask_in_audit` TINYINT(1) NOT NULL DEFAULT 1,
  `description` VARCHAR(255) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_cli_cred_code` (`cli_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `cli_exec_audit` (
  `id` BIGINT NOT NULL AUTO_INCREMENT,
  `trace_id` VARCHAR(64) NOT NULL,
  `cli_code` VARCHAR(64) NOT NULL,
  `command_name` VARCHAR(64) NOT NULL,
  `subcommand` VARCHAR(160) DEFAULT '',
  `exec_mode` VARCHAR(24) NOT NULL,
  `caller_user_id` VARCHAR(64) DEFAULT '',
  `caller_name` VARCHAR(80) DEFAULT '',
  `client_host` VARCHAR(64) DEFAULT '',
  `client_cli_version` VARCHAR(32) DEFAULT '',
  `masked_args` VARCHAR(500) DEFAULT '',
  `policy_decision` VARCHAR(32) NOT NULL,
  `hitl_order_no` VARCHAR(64) DEFAULT '',
  `exit_code` INT DEFAULT 0,
  `latency_ms` INT DEFAULT 0,
  `output_summary` VARCHAR(1000) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL,
  PRIMARY KEY (`id`),
  INDEX `idx_cli_audit_time` (`cli_code`, `created_at`),
  INDEX `idx_cli_audit_caller` (`caller_user_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `cli_install` (
  `id` VARCHAR(64) NOT NULL,
  `user_id` VARCHAR(64) NOT NULL,
  `cli_code` VARCHAR(64) NOT NULL,
  `command_name` VARCHAR(64) NOT NULL,
  `name_cn` VARCHAR(160) DEFAULT '',
  `installed_version` VARCHAR(32) NOT NULL DEFAULT 'v1.0.0',
  `os_arch` VARCHAR(32) DEFAULT 'darwin-arm64',
  `install_mode` VARCHAR(24) DEFAULT 'IH_WRAPPER',
  `installed_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_cli_install_user_cli` (`user_id`, `cli_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 40. 岗位能力包主表（虚拟聚合 MCP / vMCP）
CREATE TABLE IF NOT EXISTS `mcp_bundle` (
  `bundle_code` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `description` VARCHAR(500) DEFAULT '',
  `exposure_mode` VARCHAR(32) NOT NULL DEFAULT 'DIRECT',
  `name_prefix_enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `target_role_codes_json` TEXT,
  `target_org_ids_json` TEXT,
  `linked_skill_codes_json` TEXT,
  `status` VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
  `version` VARCHAR(32) NOT NULL DEFAULT 'v1.0.0',
  `order_no` VARCHAR(64) DEFAULT '',
  `created_by` VARCHAR(80) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `created_at` VARCHAR(32) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  `published_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`bundle_code`),
  INDEX `idx_bundle_status` (`status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 41. 岗位能力包精选工具映射表
CREATE TABLE IF NOT EXISTS `mcp_bundle_tool` (
  `id` VARCHAR(64) NOT NULL,
  `bundle_code` VARCHAR(64) NOT NULL,
  `source_mcp_code` VARCHAR(64) NOT NULL,
  `source_mcp_name` VARCHAR(160) DEFAULT '',
  `source_type` VARCHAR(24) NOT NULL DEFAULT 'NATIVE',
  `domain_prefix` VARCHAR(48) DEFAULT '',
  `original_tool_name` VARCHAR(160) NOT NULL,
  `exposed_tool_name` VARCHAR(200) NOT NULL,
  `tool_description` VARCHAR(500) DEFAULT '',
  `input_schema_json` TEXT,
  `risk_level` VARCHAR(24) NOT NULL DEFAULT 'READ_ONLY',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (`id`),
  INDEX `idx_bundle_tool_code` (`bundle_code`, `enabled`),
  INDEX `idx_bundle_tool_src` (`source_mcp_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 42. MCP 运行时契约基线与防 Rug-Pull 巡检表 (v4.5)
CREATE TABLE IF NOT EXISTS `mcp_contract_baseline` (
  `mcp_code` VARCHAR(64) NOT NULL,
  `mcp_name` VARCHAR(160) DEFAULT '',
  `locked_version` VARCHAR(32) DEFAULT 'v1.0.0',
  `baseline_sha256` VARCHAR(128) NOT NULL,
  `baseline_tools_json` LONGTEXT,
  `latest_sha256` VARCHAR(128) NOT NULL,
  `latest_tools_json` LONGTEXT,
  `drift_status` VARCHAR(32) NOT NULL DEFAULT 'MATCHED',
  `prompt_injection_hits_json` TEXT,
  `circuit_broken` TINYINT(1) NOT NULL DEFAULT 0,
  `reapprove_order_no` VARCHAR(64) DEFAULT '',
  `last_checked_at` VARCHAR(32) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`mcp_code`),
  INDEX `idx_contract_drift` (`drift_status`, `circuit_broken`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 43. 运行时响应敏感信息与密钥脱敏规则表 (v4.5)
CREATE TABLE IF NOT EXISTS `runtime_pii_rule` (
  `id` VARCHAR(64) NOT NULL,
  `rule_code` VARCHAR(64) NOT NULL,
  `rule_name` VARCHAR(160) NOT NULL,
  `category` VARCHAR(32) NOT NULL DEFAULT 'BUILTIN_PII',
  `pattern_regex` VARCHAR(512) NOT NULL,
  `mask_strategy` VARCHAR(32) NOT NULL DEFAULT 'MASK_KEEP_EDGE',
  `replacement_tag` VARCHAR(80) DEFAULT '[REDACTED]',
  `sample_before` VARCHAR(255) DEFAULT '',
  `sample_after` VARCHAR(255) DEFAULT '',
  `description` VARCHAR(300) DEFAULT '',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `locked` TINYINT(1) NOT NULL DEFAULT 0,
  `hit_count` BIGINT NOT NULL DEFAULT 0,
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_pii_rule_code` (`rule_code`),
  INDEX `idx_pii_enabled` (`enabled`, `category`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 44. SIEM 审计日志实时外推通道表 (v4.6)
CREATE TABLE IF NOT EXISTS `siem_export_sink` (
  `id` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `sink_type` VARCHAR(32) NOT NULL DEFAULT 'WEBHOOK_JSON',
  `endpoint_url` VARCHAR(400) NOT NULL,
  `auth_header` VARCHAR(80) DEFAULT 'Authorization',
  `auth_token_enc` TEXT,
  `categories_csv` VARCHAR(160) DEFAULT 'SECURITY,AUTH',
  `min_risk_level` VARCHAR(16) NOT NULL DEFAULT 'MEDIUM',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `sent_count` BIGINT NOT NULL DEFAULT 0,
  `failed_count` BIGINT NOT NULL DEFAULT 0,
  `last_sent_at` VARCHAR(32) DEFAULT '',
  `last_status` VARCHAR(32) DEFAULT 'IDLE',
  `last_error` VARCHAR(300) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_siem_enabled` (`enabled`, `sink_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;


-- 45. Nacos 注册中心连接配置表 (v4.7)
CREATE TABLE IF NOT EXISTS `nacos_registry_config` (
  `id` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `server_addr` VARCHAR(320) NOT NULL,
  `namespace_id` VARCHAR(120) NOT NULL DEFAULT 'public',
  `group_name` VARCHAR(120) NOT NULL DEFAULT 'DEFAULT_GROUP',
  `auth_mode` VARCHAR(32) NOT NULL DEFAULT 'NONE',
  `username` VARCHAR(120) DEFAULT '',
  `secret_enc` TEXT,
  `openapi_path` VARCHAR(160) NOT NULL DEFAULT '/v3/api-docs',
  `ai_registry_group` VARCHAR(120) NOT NULL DEFAULT 'INTELLIHUB_AI_REGISTRY',
  `auto_reverse_sync` TINYINT(1) NOT NULL DEFAULT 0,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `last_sync_at` VARCHAR(32) DEFAULT '',
  `last_status` VARCHAR(32) DEFAULT 'IDLE',
  `last_summary` VARCHAR(400) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_nacos_enabled` (`enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 46. Nacos 双向同步目录与推送记录表 (v4.7)
CREATE TABLE IF NOT EXISTS `nacos_sync_record` (
  `id` VARCHAR(64) NOT NULL,
  `registry_id` VARCHAR(64) NOT NULL,
  `direction` VARCHAR(24) NOT NULL DEFAULT 'PULL_SERVICE',
  `nacos_service_name` VARCHAR(200) NOT NULL,
  `protocol` VARCHAR(32) NOT NULL DEFAULT 'SPRING_CLOUD',
  `instance_count` INT NOT NULL DEFAULT 0,
  `healthy_instances` INT NOT NULL DEFAULT 0,
  `base_url` VARCHAR(320) DEFAULT '',
  `openapi_endpoint` VARCHAR(360) DEFAULT '',
  `api_count` INT NOT NULL DEFAULT 0,
  `discovered_apis_json` LONGTEXT,
  `linked_source_id` VARCHAR(64) DEFAULT '',
  `linked_asset_code` VARCHAR(64) DEFAULT '',
  `payload_preview_json` LONGTEXT,
  `sync_status` VARCHAR(32) NOT NULL DEFAULT 'DISCOVERED',
  `message` VARCHAR(400) DEFAULT '',
  `synced_by` VARCHAR(80) DEFAULT '',
  `synced_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_nacos_rec_reg_dir` (`registry_id`, `direction`),
  INDEX `idx_nacos_rec_asset` (`linked_asset_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 47. 全链路分布式调用追踪 Span 表（v4.8：vMCP / MCP / API 代理 / CLI 沙箱 / 契约校验 / SSRF / PII 脱敏）
CREATE TABLE IF NOT EXISTS `trace_span` (
  `span_id` VARCHAR(64) NOT NULL,
  `trace_id` VARCHAR(64) NOT NULL,
  `parent_span_id` VARCHAR(64) DEFAULT '',
  `root_type` VARCHAR(24) NOT NULL DEFAULT 'MCP_CALL',
  `span_kind` VARCHAR(32) NOT NULL DEFAULT 'UPSTREAM_PROXY',
  `service_code` VARCHAR(64) DEFAULT '',
  `service_name` VARCHAR(160) DEFAULT '',
  `operation_name` VARCHAR(200) NOT NULL DEFAULT '',
  `actor_id` VARCHAR(64) DEFAULT '',
  `actor_name` VARCHAR(80) DEFAULT '',
  `org_code` VARCHAR(64) DEFAULT '',
  `org_name` VARCHAR(128) DEFAULT '',
  `start_epoch_ms` BIGINT NOT NULL DEFAULT 0,
  `duration_ms` INT NOT NULL DEFAULT 0,
  `status` VARCHAR(24) NOT NULL DEFAULT 'OK',
  `security_tags_json` TEXT,
  `input_preview` TEXT,
  `output_preview` TEXT,
  `error_code` VARCHAR(64) DEFAULT '',
  `error_message` VARCHAR(400) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`span_id`),
  INDEX `idx_trace_span_tid` (`trace_id`, `start_epoch_ms`),
  INDEX `idx_trace_span_created` (`created_at`),
  INDEX `idx_trace_span_svc` (`service_code`, `status`),
  INDEX `idx_trace_span_org` (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 48. 渠道连接器配置表（v4.9：支持安装生命周期 + 内置模板多实例/自定义渠道 + 企业应用 App ID/Secret 与 Webhook 双模式）
CREATE TABLE IF NOT EXISTS `im_webhook_channel` (
  `id` VARCHAR(64) NOT NULL,
  `platform` VARCHAR(32) NOT NULL DEFAULT 'FEISHU',
  `category` VARCHAR(24) NOT NULL DEFAULT 'IM',
  `region` VARCHAR(24) NOT NULL DEFAULT 'DOMESTIC',
  `name` VARCHAR(128) NOT NULL DEFAULT '',
  `description` VARCHAR(300) DEFAULT '',
  `builtin` TINYINT(1) NOT NULL DEFAULT 1,
  `installed` TINYINT(1) NOT NULL DEFAULT 0,
  `auth_mode` VARCHAR(24) NOT NULL DEFAULT 'ENTERPRISE_APP',
  `app_id` VARCHAR(160) DEFAULT '',
  `app_secret_enc` TEXT,
  `app_secret_mask` VARCHAR(64) DEFAULT '',
  `delivery_mode` VARCHAR(32) NOT NULL DEFAULT 'DM_AND_GROUP',
  `target_chat_id` VARCHAR(160) DEFAULT '',
  `extra_config_json` TEXT,
  `webhook_url` VARCHAR(512) NOT NULL DEFAULT '',
  `signing_secret_enc` TEXT,
  `card_locale` VARCHAR(16) NOT NULL DEFAULT 'AUTO',
  `h5_base_url` VARCHAR(320) DEFAULT '',
  `enabled` TINYINT(1) NOT NULL DEFAULT 0,
  `sent_count` INT NOT NULL DEFAULT 0,
  `last_status` VARCHAR(32) NOT NULL DEFAULT 'IDLE',
  `last_latency_ms` INT NOT NULL DEFAULT 0,
  `last_error` VARCHAR(400) DEFAULT '',
  `last_tested_at` VARCHAR(32) DEFAULT '',
  `updated_by` VARCHAR(80) DEFAULT '',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_im_ch_platform` (`platform`, `installed`, `enabled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 49. 企业 IM 审批通知推送日志与卡片载荷快照表（v4.9）
CREATE TABLE IF NOT EXISTS `im_notify_log` (
  `id` VARCHAR(64) NOT NULL,
  `channel_id` VARCHAR(64) NOT NULL,
  `platform` VARCHAR(32) NOT NULL,
  `channel_name` VARCHAR(128) DEFAULT '',
  `order_no` VARCHAR(64) NOT NULL DEFAULT '',
  `order_type` VARCHAR(40) NOT NULL DEFAULT '',
  `node_id` VARCHAR(64) DEFAULT '',
  `node_name` VARCHAR(128) DEFAULT '',
  `title` VARCHAR(255) DEFAULT '',
  `target_url` VARCHAR(512) DEFAULT '',
  `payload_preview_json` LONGTEXT,
  `delivery_status` VARCHAR(32) NOT NULL DEFAULT 'SIMULATED',
  `latency_ms` INT NOT NULL DEFAULT 0,
  `error_message` VARCHAR(400) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`id`),
  INDEX `idx_im_log_order` (`order_no`, `created_at`),
  INDEX `idx_im_log_ch` (`channel_id`, `created_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 50. 审批人个人 IM 待办提醒偏好表（v4.9：门户流程中心一键订阅）
CREATE TABLE IF NOT EXISTS `im_user_pref` (
  `user_id` VARCHAR(64) NOT NULL,
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `mention_identity` VARCHAR(160) DEFAULT '',
  `preferred_locale` VARCHAR(16) NOT NULL DEFAULT 'AUTO',
  `updated_at` VARCHAR(32) DEFAULT '',
  PRIMARY KEY (`user_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 51. 四域在线评测集主表（v5.2：MCP / Skill / CLI / vMCP 回归基准与审批门禁）
CREATE TABLE IF NOT EXISTS `eval_suite` (
  `suite_id` VARCHAR(64) NOT NULL,
  `suite_code` VARCHAR(64) NOT NULL,
  `name` VARCHAR(160) NOT NULL,
  `asset_type` VARCHAR(24) NOT NULL DEFAULT 'MCP',
  `asset_code` VARCHAR(80) NOT NULL DEFAULT '',
  `asset_name` VARCHAR(160) DEFAULT '',
  `eval_mode` VARCHAR(40) NOT NULL DEFAULT 'VERSION_REGRESSION',
  `description` VARCHAR(500) DEFAULT '',
  `revision` INT NOT NULL DEFAULT 1,
  `content_hash` VARCHAR(64) DEFAULT '',
  `gate_mode` VARCHAR(16) NOT NULL DEFAULT 'WARN',
  `min_pass_score` DOUBLE NOT NULL DEFAULT 85.0,
  `max_regression_drop` DOUBLE NOT NULL DEFAULT 5.0,
  `judge_model_id` VARCHAR(64) DEFAULT '',
  `baseline_run_id` VARCHAR(64) DEFAULT '',
  `weights_json` TEXT,
  `org_code` VARCHAR(64) DEFAULT '00601',
  `status` VARCHAR(24) NOT NULL DEFAULT 'ACTIVE',
  `created_by` VARCHAR(64) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL DEFAULT '',
  `updated_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`suite_id`),
  UNIQUE KEY `uk_eval_suite_code` (`suite_code`),
  INDEX `idx_eval_suite_asset` (`asset_type`, `asset_code`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 52. 评测用例表（v5.2：支持标准回归、Skill 触发正/负样本、安全红线、盲测路由与 Trace 沉淀）
CREATE TABLE IF NOT EXISTS `eval_case` (
  `case_id` VARCHAR(64) NOT NULL,
  `suite_id` VARCHAR(64) NOT NULL,
  `title` VARCHAR(180) NOT NULL,
  `case_kind` VARCHAR(32) NOT NULL DEFAULT 'STANDARD',
  `prompt` TEXT NOT NULL,
  `expected_tool` VARCHAR(160) DEFAULT '',
  `assertions_json` LONGTEXT,
  `rubric_json` TEXT,
  `weight` DOUBLE NOT NULL DEFAULT 1.0,
  `source_trace_id` VARCHAR(64) DEFAULT '',
  `enabled` TINYINT(1) NOT NULL DEFAULT 1,
  `sort_order` INT NOT NULL DEFAULT 0,
  `created_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`case_id`),
  INDEX `idx_eval_case_suite` (`suite_id`, `enabled`, `sort_order`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 53. 评测执行批次表（v5.2：三维度评分、域专属指标与门禁结论）
CREATE TABLE IF NOT EXISTS `eval_run` (
  `run_id` VARCHAR(64) NOT NULL,
  `suite_id` VARCHAR(64) NOT NULL,
  `suite_revision` INT NOT NULL DEFAULT 1,
  `asset_version` VARCHAR(40) NOT NULL DEFAULT '1.0.0',
  `baseline_run_id` VARCHAR(64) DEFAULT '',
  `trigger_type` VARCHAR(32) NOT NULL DEFAULT 'MANUAL',
  `status` VARCHAR(24) NOT NULL DEFAULT 'PASSED',
  `total_score` DOUBLE NOT NULL DEFAULT 0.0,
  `func_score` DOUBLE NOT NULL DEFAULT 0.0,
  `safety_score` DOUBLE NOT NULL DEFAULT 0.0,
  `perf_score` DOUBLE NOT NULL DEFAULT 0.0,
  `baseline_score_delta` DOUBLE NOT NULL DEFAULT 0.0,
  `domain_metrics_json` TEXT,
  `pass_count` INT NOT NULL DEFAULT 0,
  `fail_count` INT NOT NULL DEFAULT 0,
  `regress_count` INT NOT NULL DEFAULT 0,
  `avg_latency_ms` INT NOT NULL DEFAULT 0,
  `total_tokens` INT NOT NULL DEFAULT 0,
  `gate_decision` VARCHAR(24) NOT NULL DEFAULT 'PASS',
  `summary_json` LONGTEXT,
  `triggered_by` VARCHAR(64) DEFAULT '',
  `started_at` VARCHAR(32) NOT NULL DEFAULT '',
  `finished_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`run_id`),
  INDEX `idx_eval_run_suite` (`suite_id`, `started_at`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- 54. 逐条用例评测结果表（v5.2：落盘前强脱敏、裁判证据引述与 Trace 关联）
CREATE TABLE IF NOT EXISTS `eval_case_result` (
  `result_id` VARCHAR(64) NOT NULL,
  `run_id` VARCHAR(64) NOT NULL,
  `case_id` VARCHAR(64) NOT NULL,
  `case_title` VARCHAR(180) DEFAULT '',
  `status` VARCHAR(24) NOT NULL DEFAULT 'PASS',
  `actual_tool` VARCHAR(160) DEFAULT '',
  `actual_output_masked` LONGTEXT,
  `assertion_results_json` LONGTEXT,
  `judge_score` DOUBLE NOT NULL DEFAULT 0.0,
  `judge_evidence_json` TEXT,
  `guard_flags_json` TEXT,
  `latency_ms` INT NOT NULL DEFAULT 0,
  `token_count` INT NOT NULL DEFAULT 0,
  `trace_id` VARCHAR(64) DEFAULT '',
  `created_at` VARCHAR(32) NOT NULL DEFAULT '',
  PRIMARY KEY (`result_id`),
  INDEX `idx_eval_res_run` (`run_id`, `case_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
