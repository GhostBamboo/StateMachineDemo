package com.test.cowork.gator.stateManage.config;

import lombok.AllArgsConstructor;
import lombok.Getter;


/**
 * 联系人状态枚举
 * <p>
 * 采用分层状态机(HSM)设计：
 * - 顶层父状态：ACTIVE_CONTACT（复合状态，包含所有活跃处理中的子状态）
 * - 顶层终态：DELETED, HIDDEN, TERMINATED
 * - 子状态：所有具体的业务状态
 */
@Getter
@AllArgsConstructor
public enum ContactStage {

    // ========== 1. 顶层父状态（复合状态） ==========
    /**
     * 复合父状态，代表联系人处于"活跃处理中"
     * 它包含了所有非终态的子状态
     * 用于承载全局转换规则
     */
    ACTIVE_CONTACT,

    // ========== 2. 顶层终态/全局状态（不属于ACTIVE_CONTACT） ==========

    /**
     * 已终止（全局操作/AI决策）
     */
    TERMINATED,

    // ========== 3. ACTIVE_CONTACT 的子状态 ==========

    // --- 初始状态 ---
    /**
     * 已解析（初始状态）
     */
    PARSED,

    // --- Enrich Agent 相关状态 ---
    /**
     * 补全中
     */
    ENRICHING,

    /**
     * 补全失败（需要人工处理）
     */
    ENRICH_FAILED,

    /**
     * 补全成功（中间状态）
     */
    ENRICHED,

    // --- Deduplicate Agent 相关状态 ---
    /**
     * 去重中
     */
    DEDUPLICATING,

    /**
     * 检测到重复（需要人工处理）
     */
    DUPLICATED_DETECTED,

    /**
     * 去重完成（中间状态）
     */
    DEDUPLICATED,

    // --- Verify Agent 相关状态 ---
    /**
     * 验证中
     */
    VERIFYING,

    /**
     * 验证完成
     */
    VERIFIED,

    // --- Writer Agent 相关状态 ---
    /**
     * 生成内容中
     */
    GENERATING,

    /**
     * 生成失败（需要人工处理）
     */
    GENERATE_FAILED,

    /**
     * 生成完成待审批（需要人工审批）
     */
    GENERATED_PENDING,

    /**
     * 生成完成已审批
     */
    GENERATED,

    // --- Plan Agent 相关状态 ---
    /**
     * 调度中
     */
    SCHEDULING,

    /**
     * 已调度
     */
    SCHEDULED,

    // --- Send Agent 相关状态 ---
    /**
     * 发送中
     */
    SENDING,

    /**
     * 已发送
     */
    SENT,

    /**
     * 发送失败
     */
    SEND_FAILED,

    // --- Monitor Agent 相关状态 ---
    /**
     * 监控中
     */
    MONITORING,

    /**
     * 已建联
     */
    CONNECTED,

    // --- Reply Handling 相关状态 ---
    /**
     * 收到回复
     */
    REPLY_RECEIVED,

    /**
     * 已断联
     */
    DISMISSED,

    /**
     * 已取消订阅
     */
    UNSUBSCRIBE;

    /**
     * 根据子状态判断父状态
     */
    public static ContactStage getParentState(ContactStage childState) {
        switch (childState) {
            // ==========ACTIVE_CONTACT 的子状态 ==========
            case PARSED:
            case ENRICHING:
            case ENRICH_FAILED:
            case ENRICHED:
            case DEDUPLICATING:
            case DUPLICATED_DETECTED:
            case DEDUPLICATED:
            case VERIFYING:
            case VERIFIED:
            case GENERATING:
            case GENERATE_FAILED:
            case GENERATED_PENDING:
            case GENERATED:
            case SCHEDULING:
            case SCHEDULED:
            case SENDING:
            case SENT:
            case SEND_FAILED:
            case MONITORING:
            case CONNECTED:
            case REPLY_RECEIVED:
            case DISMISSED:
                return ACTIVE_CONTACT;

            // ========== 2. 顶层终态/全局状态 ==========
            case TERMINATED:
            case UNSUBSCRIBE:
            default:
                // 顶层状态或未知状态，没有父状态
                return null;
        }
    }
}

