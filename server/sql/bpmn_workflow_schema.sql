-- 企业级内部 MCP 管理平台 · BPMN 2.0 审批流程引擎 MySQL 8.0 DDL (Spec v2.2)
CREATE DATABASE IF NOT EXISTS `mcp_platform`
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE `mcp_platform`;

-- 1. BPMN 2.0 流程定义表（支持多作用域、多版本与默认路由）
CREATE TABLE IF NOT EXISTS `wf_process_def` (
  `id` VARCHAR(64) NOT NULL COMMENT '流程主键 ID',
  `process_key` VARCHAR(100) NOT NULL COMMENT '流程标识 Key',
  `name` VARCHAR(200) NOT NULL COMMENT '流程名称',
  `description` VARCHAR(500) DEFAULT '' COMMENT '流程说明',
  `scope_type` ENUM('GLOBAL', 'ORG', 'CATEGORY', 'USER') NOT NULL DEFAULT 'GLOBAL' COMMENT '作用域类型',
  `scope_id` VARCHAR(64) NOT NULL DEFAULT 'ALL' COMMENT '作用域 ID（机构码/分类ID/用户ID/ALL）',
  `scope_label` VARCHAR(120) NOT NULL DEFAULT '平台全局' COMMENT '作用域展示名',
  `trigger_event` ENUM('MCP_CREATE_PUBLISH', 'MCP_CHANGE', 'MCP_SUBSCRIBE') NOT NULL DEFAULT 'MCP_CREATE_PUBLISH' COMMENT '触发时机',
  `version` INT NOT NULL DEFAULT 1 COMMENT '版本号',
  `is_default` TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否作用域默认流程',
  `status` ENUM('DRAFT', 'ACTIVE', 'ARCHIVED') NOT NULL DEFAULT 'DRAFT' COMMENT '状态',
  `chain_preview` VARCHAR(500) DEFAULT '' COMMENT '审批链路摘要预览',
  `bpmn_xml` LONGTEXT NOT NULL COMMENT '标准 OMG BPMN 2.0 XML',
  `created_by` VARCHAR(64) NOT NULL COMMENT '创建人 ID',
  `created_by_name` VARCHAR(64) NOT NULL COMMENT '创建人姓名',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `updated_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
  PRIMARY KEY (`id`),
  INDEX `idx_scope_trigger_status` (`scope_type`, `scope_id`, `trigger_event`, `status`),
  INDEX `idx_process_key` (`process_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='BPMN 2.0 审批流程定义表';

-- 2. BPMN 2.0 流程运行实例表（在途隔离：固化创建时的 XML 快照）
CREATE TABLE IF NOT EXISTS `wf_process_instance` (
  `instance_id` VARCHAR(64) NOT NULL COMMENT '流程实例 ID',
  `order_no` VARCHAR(64) NOT NULL COMMENT '关联 C04 审批工单号',
  `mcp_code` VARCHAR(64) NOT NULL COMMENT '关联 MCP 编码',
  `process_def_id` VARCHAR(64) NOT NULL COMMENT '流程定义 ID',
  `process_name` VARCHAR(200) NOT NULL COMMENT '流程名称快照',
  `process_version` INT NOT NULL DEFAULT 1 COMMENT '流程版本号快照',
  `bpmn_xml_snapshot` LONGTEXT NOT NULL COMMENT '创建时固化的 BPMN 2.0 XML 快照',
  `current_node_ids` JSON NOT NULL COMMENT '当前待办节点 ID 数组',
  `completed_node_ids` JSON NOT NULL COMMENT '已通过节点 ID 数组',
  `rejected_node_ids` JSON NOT NULL COMMENT '已驳回节点 ID 数组',
  `context_json` JSON NOT NULL COMMENT '流程上下文变量（invokeMode/hasHighRiskTool 等）',
  `status` ENUM('RUNNING', 'APPROVED', 'REJECTED') NOT NULL DEFAULT 'RUNNING' COMMENT '实例状态',
  `started_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  `ended_at` DATETIME NULL DEFAULT NULL,
  PRIMARY KEY (`instance_id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  INDEX `idx_mcp_code` (`mcp_code`),
  INDEX `idx_def_status` (`process_def_id`, `status`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='BPMN 2.0 审批流程运行实例表';

-- 3. 流程节点审批与自动任务执行日志表
CREATE TABLE IF NOT EXISTS `wf_task_log` (
  `task_id` VARCHAR(64) NOT NULL COMMENT '任务日志 ID',
  `instance_id` VARCHAR(64) NOT NULL COMMENT '流程实例 ID',
  `order_no` VARCHAR(64) NOT NULL COMMENT '关联工单号',
  `node_id` VARCHAR(100) NOT NULL COMMENT 'BPMN 元素 ID',
  `node_name` VARCHAR(200) NOT NULL COMMENT 'BPMN 节点名称',
  `node_type` VARCHAR(40) NOT NULL COMMENT 'UserTask / ServiceTask / Gateway',
  `assignee_id` VARCHAR(64) DEFAULT NULL COMMENT '处理人 ID 或 SYSTEM',
  `assignee_name` VARCHAR(100) DEFAULT NULL COMMENT '处理人姓名或系统服务',
  `decision` ENUM('APPROVE', 'REJECT', 'AUTO_PASS', 'AUTO_FAIL') NOT NULL COMMENT '执行结果',
  `comment` VARCHAR(500) DEFAULT '' COMMENT '审批意见或自动探测摘要',
  `created_at` DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (`task_id`),
  INDEX `idx_instance_time` (`instance_id`, `created_at`),
  INDEX `idx_order_no` (`order_no`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci COMMENT='BPMN 2.0 审批任务执行轨迹表';
