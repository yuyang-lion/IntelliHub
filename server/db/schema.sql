-- =====================================================================
-- 企业连接器平台（Enterprise Connector Platform v3.0）MySQL 8.0 表结构
-- 覆盖：IAM 组织/用户/角色 + MCP 连接器 + Skill 连接器 + 审批工单 + 全链路审计
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `enterprise_connector_platform`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_0900_ai_ci;

USE `enterprise_connector_platform`;

-- 1. 服务机构表
CREATE TABLE IF NOT EXISTS `connector_org` (
  `org_code`   VARCHAR(16)  NOT NULL COMMENT '5位服务机构编码',
  `org_name`   VARCHAR(128) NOT NULL COMMENT '服务机构名称',
  `dept_code`  VARCHAR(16)  NOT NULL COMMENT '3位归属组织码',
  `dept_name`  VARCHAR(128) NOT NULL COMMENT '归属组织名称',
  `status`     VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务机构表';

-- 2. 应用表
CREATE TABLE IF NOT EXISTS `connector_app` (
  `app_code`   VARCHAR(24)  NOT NULL COMMENT '8位应用编码',
  `org_code`   VARCHAR(16)  NOT NULL,
  `app_name`   VARCHAR(128) NOT NULL,
  `gateway`    VARCHAR(128) NOT NULL,
  `max_qps`    INT          NOT NULL DEFAULT 300,
  `timeout_ms` INT          NOT NULL DEFAULT 15000,
  `key_admin`  VARCHAR(128) NOT NULL COMMENT '唯一主密钥管理员',
  `status`     VARCHAR(16)  NOT NULL DEFAULT 'CREATED',
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`app_code`),
  KEY `idx_app_org` (`org_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='企业应用表';

-- 3. MCP 连接器主表
CREATE TABLE IF NOT EXISTS `connector_mcp` (
  `mcp_code`      VARCHAR(24)  NOT NULL COMMENT 'M+5位机构码+5位序号',
  `app_code`      VARCHAR(24)  NOT NULL,
  `org_name`      VARCHAR(128) NOT NULL,
  `name_en`       VARCHAR(128) NOT NULL,
  `name_cn`       VARCHAR(128) NOT NULL,
  `invoke_mode`   VARCHAR(16)  NOT NULL DEFAULT 'REMOTE' COMMENT 'REMOTE / LOCAL',
  `transport_json` JSON        NOT NULL,
  `auth_mode`     VARCHAR(32)  NOT NULL DEFAULT 'OAUTH21_OR_BEARER',
  `identity_mode` VARCHAR(32)  NOT NULL DEFAULT 'OBO_TOKEN_EXCHANGE',
  `category_id`   VARCHAR(32)  NOT NULL,
  `category_name` VARCHAR(64)  NOT NULL,
  `tags_json`     JSON         NULL,
  `featured`      TINYINT(1)   NOT NULL DEFAULT 0,
  `health`        VARCHAR(16)  NOT NULL DEFAULT 'HEALTHY',
  `status`        VARCHAR(24)  NOT NULL DEFAULT 'DRAFT',
  `market_status` VARCHAR(24)  NOT NULL DEFAULT 'UNLISTED',
  `trial_enabled` TINYINT(1)   NOT NULL DEFAULT 1,
  `trial_hours`   INT          NOT NULL DEFAULT 2,
  `trial_quota`   INT          NOT NULL DEFAULT 25,
  `endpoint`      VARCHAR(255) NULL,
  `timeout_ms`    INT          NOT NULL DEFAULT 15000,
  `max_qps`       INT          NOT NULL DEFAULT 300,
  `summary`       TEXT         NULL,
  `usage_md`      TEXT         NULL,
  `tools_json`    JSON         NOT NULL,
  `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`mcp_code`),
  UNIQUE KEY `uk_mcp_name_en` (`name_en`),
  KEY `idx_mcp_market` (`market_status`, `category_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='MCP 连接器资产表';

-- 4. MCP 订阅与凭证表
CREATE TABLE IF NOT EXISTS `connector_subscription` (
  `id`                VARCHAR(32)  NOT NULL,
  `mcp_code`          VARCHAR(24)  NOT NULL,
  `grant_type`        VARCHAR(16)  NOT NULL COMMENT 'TRIAL / FORMAL',
  `app_code`          VARCHAR(24)  NULL,
  `app_name`          VARCHAR(128) NOT NULL,
  `user_id`           VARCHAR(64)  NOT NULL,
  `allowed_tools_json` JSON        NULL,
  `token_hash`        VARCHAR(128) NOT NULL,
  `grace_old_token`   VARCHAR(128) NULL,
  `grace_expire_at`   DATETIME     NULL,
  `remaining_quota`   INT          NULL,
  `total_quota`       INT          NULL,
  `expire_at`         VARCHAR(32)  NOT NULL,
  `status`            VARCHAR(16)  NOT NULL DEFAULT 'ACTIVE',
  `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_sub_mcp_user` (`mcp_code`, `user_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='MCP 授权与凭证表';

-- 5. Skill 连接器主表 (v3.0 新增)
CREATE TABLE IF NOT EXISTS `connector_skill` (
  `skill_code`            VARCHAR(24)  NOT NULL COMMENT 'S+5位机构码+5位序号',
  `slug`                  VARCHAR(128) NOT NULL COMMENT '@org/skill-slug',
  `name_cn`               VARCHAR(128) NOT NULL,
  `org_name`              VARCHAR(128) NOT NULL,
  `author`                VARCHAR(64)  NOT NULL,
  `category_id`           VARCHAR(32)  NOT NULL,
  `category_name`         VARCHAR(64)  NOT NULL,
  `version`               VARCHAR(32)  NOT NULL DEFAULT 'v1.0.0',
  `license`               VARCHAR(64)  NOT NULL DEFAULT 'Enterprise Internal',
  `featured`              TINYINT(1)   NOT NULL DEFAULT 0,
  `official`              TINYINT(1)   NOT NULL DEFAULT 0,
  `status`                VARCHAR(24)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHING / PUBLISHED',
  `market_status`         VARCHAR(24)  NOT NULL DEFAULT 'UNLISTED' COMMENT 'LISTED / UNLISTED',
  `installs`              INT          NOT NULL DEFAULT 0,
  `stars`                 INT          NOT NULL DEFAULT 0,
  `icon_text`             VARCHAR(8)   NOT NULL DEFAULT '技',
  `icon_bg`               VARCHAR(16)  NOT NULL DEFAULT '#EDE9FE',
  `icon_color`            VARCHAR(16)  NOT NULL DEFAULT '#6D28D9',
  `summary`               TEXT         NULL,
  `trigger_desc`          TEXT         NULL COMMENT 'L1 渐进式披露触发条件描述',
  `tags_json`             JSON         NULL,
  `compatible_agents_json` JSON        NULL,
  `bound_mcps_json`       JSON         NULL COMMENT '依赖绑定的企业 MCP 编码列表',
  `versions_json`         JSON         NULL,
  `updated_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`skill_code`),
  UNIQUE KEY `uk_skill_slug` (`slug`),
  KEY `idx_skill_market` (`market_status`, `category_id`),
  KEY `idx_skill_installs` (`installs`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Skill 连接器资产主表';

-- 6. Skill 目录文件表 (Progressive Disclosure)
CREATE TABLE IF NOT EXISTS `connector_skill_file` (
  `id`         BIGINT       NOT NULL AUTO_INCREMENT,
  `skill_code` VARCHAR(24)  NOT NULL,
  `version`    VARCHAR(32)  NOT NULL,
  `file_path`  VARCHAR(255) NOT NULL COMMENT 'SKILL.md / references/* / scripts/* / assets/*',
  `file_type`  VARCHAR(32)  NOT NULL DEFAULT 'markdown',
  `size_label` VARCHAR(32)  NOT NULL DEFAULT '1.0 KB',
  `content`    LONGTEXT     NOT NULL,
  `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_skill_ver_path` (`skill_code`, `version`, `file_path`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Skill 目录与文件内容表';

-- 7. Skill 磐舟安全扫描报告表
CREATE TABLE IF NOT EXISTS `connector_skill_scan` (
  `scan_id`               VARCHAR(32)  NOT NULL,
  `skill_code`            VARCHAR(24)  NOT NULL,
  `version`               VARCHAR(32)  NOT NULL,
  `status`                VARCHAR(16)  NOT NULL DEFAULT 'PASSED' COMMENT 'PASSED / FAILED',
  `engine`                VARCHAR(64)  NOT NULL,
  `prompt_injection_risk` VARCHAR(64)  NOT NULL,
  `script_risk`           VARCHAR(64)  NOT NULL,
  `sha256`                VARCHAR(128) NOT NULL,
  `scanned_at`            DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`scan_id`),
  KEY `idx_scan_skill` (`skill_code`, `version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Skill 安全扫描报告表';

-- 8. 用户 Skill 安装记录表
CREATE TABLE IF NOT EXISTS `connector_skill_install` (
  `id`           VARCHAR(32)  NOT NULL,
  `skill_code`   VARCHAR(24)  NOT NULL,
  `user_id`      VARCHAR(64)  NOT NULL,
  `client`       VARCHAR(64)  NOT NULL DEFAULT 'CLI',
  `install_path` VARCHAR(255) NOT NULL,
  `installed_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_user_skill` (`user_id`, `skill_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='用户 Skill 安装分发记录表';

-- 9. 统一审批工单表 (MCP + Skill)
CREATE TABLE IF NOT EXISTS `connector_order` (
  `order_no`       VARCHAR(32)  NOT NULL,
  `order_type`     VARCHAR(32)  NOT NULL COMMENT 'PUBLISH_VERIFY / CHANGE / SUBSCRIBE / SKILL_PUBLISH',
  `title`          VARCHAR(255) NOT NULL,
  `target_code`    VARCHAR(24)  NOT NULL COMMENT 'mcpCode 或 skillCode',
  `app_code`       VARCHAR(24)  NULL,
  `applicant_id`   VARCHAR(64)  NOT NULL,
  `applicant_name` VARCHAR(128) NOT NULL,
  `org_code`       VARCHAR(16)  NOT NULL,
  `status`         VARCHAR(16)  NOT NULL DEFAULT 'PENDING',
  `reason`         TEXT         NULL,
  `comment`        TEXT         NULL,
  `probe_json`     JSON         NULL,
  `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`order_no`),
  KEY `idx_order_status` (`status`, `order_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一审批与验证工单表';

-- 10. 全链路审计日志表
CREATE TABLE IF NOT EXISTS `connector_audit_log` (
  `id`           BIGINT       NOT NULL AUTO_INCREMENT,
  `trace_id`     VARCHAR(64)  NOT NULL,
  `message_id`   VARCHAR(64)  NOT NULL,
  `asset_code`   VARCHAR(24)  NOT NULL COMMENT 'MCP 或 Skill 编码',
  `asset_name`   VARCHAR(128) NOT NULL,
  `tool_name`    VARCHAR(128) NOT NULL,
  `caller`       VARCHAR(128) NOT NULL,
  `agent`        VARCHAR(128) NOT NULL,
  `latency_ms`   INT          NOT NULL DEFAULT 0,
  `status`       VARCHAR(32)  NOT NULL,
  `req_summary`  TEXT         NULL,
  `resp_summary` TEXT         NULL,
  `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  KEY `idx_audit_trace` (`trace_id`),
  KEY `idx_audit_msg` (`message_id`),
  KEY `idx_audit_asset` (`asset_code`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='全链路安全审计日志表';
