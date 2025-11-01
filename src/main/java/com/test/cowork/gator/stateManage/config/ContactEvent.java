package com.test.cowork.gator.stateManage.config;

/**
 * 联系人事件枚举
 * 
 * 分类：
 * A. 全局高优先级事件（由人工或外部系统触发）
 * B. AI自动化流程事件（由Agent触发）
 * C. 人工操作流程事件（由前端Task接口触发）
 */
public enum ContactEvent {

    // ========== 0. 初始状态 ==========
    INIT_PARSE,

    // ========== A. 全局高优先级事件 ==========
    /**
     * 收到回复 (任何状态 -> Reply Received)
     */
    EXTERNAL_REPLY_RECEIVED,

    /**
     * 收到退订请求 (任何状态 -> Unsubscribe)
     */
    EXTERNAL_UNSUBSCRIBE,

    /**
     * 联系人信息被编辑 (任何状态 -> Parsed)
     */
    EXTERNAL_CONTACT_EDITED,

    /**
     * 新增发件邮箱后重启 (Terminated -> Enriching)
     */
    EXTERNAL_SENDER_ADDED,

    // ========== B. AI自动化流程事件 ==========

    // --- 1. Enrich ---
    /**
     * (推断) 开始补全 (Parsed -> Enriching)
     */
    AGENT_ENRICH_START,
    /**
     * 补全成功 (Enriching -> Enriched)
     */
    AGENT_ENRICH_COMPLETED,
    /**
     * 补全失败 (Enriching -> Enriching Failed)
     */
    AGENT_ENRICH_FAILED,

    // --- 2. Deduplicate ---
    /**
     * 开始去重 (Enriched -> Deduplicating)
     */
    AGENT_DEDUPLICATE_START,
    /**
     * 去重完成,无重复 (Deduplicating -> Deduplicated)
     */
    AGENT_DEDUPLICATE_COMPLETED,
    /**
     * 检测到重复 (Deduplicating -> Duplication Detected)
     */
    AGENT_DUPLICATION_DETECTED,

    // --- 3. Verify ---
    /**
     * 开始验证 (Deduplicated -> Verifying)
     */
    AGENT_VERIFY_START,
    /**
     * 验证完成 (Verifying -> Verified)
     */
    AGENT_VERIFY_COMPLETED,
    /**
     * 无有效邮箱 (Verifying -> Terminated)
     */
    AGENT_VERIFY_NO_EMAIL,

    // --- 4. Generate ---
    /**
     * 开始生成邮件 (Verified -> Generating)
     */
    AGENT_GENERATE_START,
    /**
     * 生成完成,待审批 (Generating -> Generated Pending)
     */
    AGENT_GENERATE_COMPLETED,
    /**
     * 生成失败 (Generating -> Generation Failed)
     */
    AGENT_GENERATE_FAILED,

    // --- 5. Schedule ---
    /**
     * 开始规划发送 (Generated -> Scheduling)
     */
    AGENT_SCHEDULE_START,
    /**
     * 规划完成 (Scheduling -> Scheduled)
     */
    AGENT_SCHEDULE_COMPLETED,
    /**
     * 规划失败,回退 (Scheduling -> Generated)
     */
    AGENT_SCHEDULE_FAILED,
    /**
     * 重新规划 (Scheduled -> Scheduling)
     */
    AGENT_RESCHEDULE,

    // --- 6. Send ---
    /**
     * 开始发送 (Scheduled -> Sending)
     */
    AGENT_SEND_START,
    /**
     * 发送成功 (Sending -> Sent)
     */
    AGENT_SEND_COMPLETED,
    /**
     * 发送失败 (Sending -> Send Failed)
     */
    AGENT_SEND_FAILED,
    /**
     * 收件人已建联 (Sent -> Connected)
     */
    AGENT_RECIPIENT_CONNECTED,
    /**
     * 最后一封信,开始监控 (Sent -> Monitoring)
     */
    AGENT_MONITOR_START,
    /**
     * 生成下一封邮件 (Sent -> Generating)
     */
    AGENT_GENERATE_NEXT,
    /**
     * 重试并重新规划 (Send Failed -> Scheduling)
     */
    AGENT_RETRY_SCHEDULE,
    /**
     * 无其他邮箱,终止 (Send Failed -> Terminated)
     */
    AGENT_SEND_TERMINATED,
    /**
     * 使用其他邮箱重试 (Send Failed -> Scheduling)
     */
    AGENT_RETRY_ALTERNATIVE,

    // ========== C. 人工恢复/操作事件 ==========

    // --- 1. Enrich ---
    /**
     * 人工重试补全 (Enriching Failed -> Enriching)
     */
    TASK_RETRY_ENRICH,
    /**
     * 终止Enrich (Enriching Failed -> Terminated)
     */
    TASK_ENRICH_ABORTED,

    // --- 2. Deduplicate ---
    /**
     * 用户确认非重复 (Duplication Detected -> Deduplicated)
     */
    TASK_CONFIRM_NO_DUPLICATE,

    // --- 4. Generate ---
    /**
     * 用户重新生成邮件 (Generated Pending -> Generating)
     */
    TASK_REGENERATE_EMAIL,
    /**
     * 重试生成 (Generation Failed -> Generating)
     */
    TASK_RETRY_GENERATE,
    /**
     * 批准邮件 (Generated Pending -> Generated)
     */
    TASK_APPROVE_EMAIL,
    /**
     * 终止邮件流程 (Generated Pending -> Terminated)
     */
    TASK_ABORT_EMAIL,
    /**
     * 终止生成流程 (Generating -> Terminated)
     */
    TASK_ABORT_GENERATE,
    /**
     * 停止外联 (Generated -> Terminated)
     */
    TASK_STOP_OUTREACH,

    // --- 7. Monitor ---
    /**
     * 用户已读并忽略 (Reply Received -> Dismissed)
     */
    TASK_DISMISS_REPLY,

    // --- 8. Contact Operation ---
    /**
     * 重启外联流程 (Terminated -> Parsed)
     */
    TASK_RESTART_OUTREACH,

    // --- 9. Common ---
    /**
     * 用户手动终止 (任何非终态 -> Terminated)
     */
    TASK_TERMINATE
}

