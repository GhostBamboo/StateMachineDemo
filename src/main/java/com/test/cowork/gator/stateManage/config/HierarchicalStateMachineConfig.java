package com.test.cowork.gator.stateManage.config;

import com.test.cowork.gator.stateManage.action.QueueNextStepAction;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.config.EnableStateMachineFactory;
import org.springframework.statemachine.config.EnumStateMachineConfigurerAdapter;
import org.springframework.statemachine.config.builders.StateMachineConfigurationConfigurer;
import org.springframework.statemachine.config.builders.StateMachineStateConfigurer;
import org.springframework.statemachine.config.builders.StateMachineTransitionConfigurer;
import org.springframework.statemachine.listener.StateMachineListener;
import org.springframework.statemachine.listener.StateMachineListenerAdapter;
import org.springframework.statemachine.state.State;
import org.springframework.statemachine.transition.Transition;

import java.util.EnumSet;

/**
 * 分层状态机配置
 * <p>
 * 核心设计：
 * 1. 分层状态机(HSM)：引入父状态ACTIVE_CONTACT，包含所有活跃处理中的子状态
 * 2. 全局转换：在父状态上定义全局转换规则，实现"从任意状态进入某个状态"
 * 3. 优先级控制：全局操作优先于AI自动化流程，实现"人工操作让步"
 * 4. 自循环：支持状态到自身的转换，实现重试逻辑
 */
@Slf4j
@Configuration
@EnableStateMachineFactory
public class HierarchicalStateMachineConfig extends EnumStateMachineConfigurerAdapter<ContactStage, ContactEvent> {

    @Autowired
    private QueueNextStepAction queueNextStepAction;

    @Bean
    public StateMachineListener<ContactStage, ContactEvent> stateChangeListener() {
        return new StateMachineListenerAdapter<ContactStage, ContactEvent>() {
            @Override
            public void stateChanged(State<ContactStage, ContactEvent> from,
                                     State<ContactStage, ContactEvent> to) {
                log.info("🔄 状态变更: {} -> {} | 完整状态链: {}",
                        from != null ? from.getIds() : "null",
                        to != null ? to.getIds() : "null",
                        to != null ? to.getIds() : "null");
            }

            @Override
            public void eventNotAccepted(Message<ContactEvent> event) {
                log.warn("⚠️  事件被拒绝: event={}, headers={}",
                        event.getPayload(),
                        event.getHeaders());
            }

            @Override
            public void stateMachineStarted(StateMachine<ContactStage, ContactEvent> stateMachine) {
                log.info("▶️  状态机已启动: id={}, state={}",
                        stateMachine.getId(),
                        stateMachine.getState().getIds());
            }

            @Override
            public void stateMachineStopped(StateMachine<ContactStage, ContactEvent> stateMachine) {
                log.info("⏹️  状态机已停止: id={}", stateMachine.getId());
            }

            @Override
            public void transition(Transition<ContactStage, ContactEvent> transition) {
                log.info("🔀 转换触发: source={}, target={}, event={}",
                        transition.getSource() != null ? transition.getSource().getId() : "null",
                        transition.getTarget() != null ? transition.getTarget().getId() : "null",
                        transition.getTrigger() != null ? transition.getTrigger().getEvent() : "null");
            }

            @Override
            public void transitionStarted(Transition<ContactStage, ContactEvent> transition) {
                log.info("▶️  转换开始: {} -> {}",
                        transition.getSource() != null ? transition.getSource().getId() : "null",
                        transition.getTarget() != null ? transition.getTarget().getId() : "null");
            }

            @Override
            public void transitionEnded(Transition<ContactStage, ContactEvent> transition) {
                log.info("✅ 转换结束: {} -> {}",
                        transition.getSource() != null ? transition.getSource().getId() : "null",
                        transition.getTarget() != null ? transition.getTarget().getId() : "null");
            }
        };
    }

    @Override
    public void configure(StateMachineConfigurationConfigurer<ContactStage, ContactEvent> config) throws Exception {
        config
                .withConfiguration()
                .autoStartup(false)
                .listener(stateChangeListener());
    }


    @Override
    public void configure(StateMachineStateConfigurer<ContactStage, ContactEvent> states) throws Exception {
        states
                .withStates()
                // 1. 定义顶层状态（终态）
                .initial(ContactStage.PARSED)  // 整个状态机的初始入口点
                .state(ContactStage.ACTIVE_CONTACT) // 父状态
                .state(ContactStage.TERMINATED)
                .state(ContactStage.UNSUBSCRIBE)

                // 2. 定义 "ACTIVE_CONTACT" 父状态
                .and()
                .withStates()
                .parent(ContactStage.ACTIVE_CONTACT)
                .initial(ContactStage.PARSED)  // 当进入父状态时，默认的第一个子状态
                .state(ContactStage.PARSED) // 显式定义 PARSED 状态，确保它是 ACTIVE_CONTACT 的子状态
                .states(EnumSet.of(
                        ContactStage.PARSED,
                        ContactStage.ENRICHING,
                        ContactStage.ENRICH_FAILED,
                        ContactStage.ENRICHED,
                        ContactStage.DEDUPLICATING,
                        ContactStage.DUPLICATED_DETECTED,
                        ContactStage.DEDUPLICATED,
                        ContactStage.VERIFYING,
                        ContactStage.VERIFIED,
                        ContactStage.GENERATING,
                        ContactStage.GENERATE_FAILED,
                        ContactStage.GENERATED_PENDING,
                        ContactStage.GENERATED,
                        ContactStage.SCHEDULING,
                        ContactStage.SCHEDULED,
                        ContactStage.SENDING,
                        ContactStage.SENT,
                        ContactStage.SEND_FAILED,
                        ContactStage.MONITORING,
                        ContactStage.CONNECTED,
                        ContactStage.REPLY_RECEIVED,
                        ContactStage.DISMISSED
                ));
    }

    @Override
    public void configure(StateMachineTransitionConfigurer<ContactStage, ContactEvent> transitions) throws Exception {

        // ===================================================================
        // A. 全局高优先级事件 (从父状态 ACTIVE_CONTACT 触发)
        // ===================================================================

        transitions
                .withExternal()
                .source(ContactStage.ACTIVE_CONTACT)
                .target(ContactStage.REPLY_RECEIVED)
                .event(ContactEvent.EXTERNAL_REPLY_RECEIVED)
                .and()

                .withExternal()
                .source(ContactStage.ACTIVE_CONTACT)
                .target(ContactStage.UNSUBSCRIBE)
                .event(ContactEvent.EXTERNAL_UNSUBSCRIBE)
                .and()

                .withExternal()
                .source(ContactStage.ACTIVE_CONTACT)
                .target(ContactStage.PARSED)
                .event(ContactEvent.EXTERNAL_CONTACT_EDITED)
                .and()

                .withExternal()
                .source(ContactStage.ACTIVE_CONTACT)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.TASK_TERMINATE) // 9. Common: 用户手动终止
                .and()

                // ===================================================================
                // B. AI 自动化流程事件
                // ===================================================================

                // --- 0. 初始启动 (推断) ---
                .withExternal()
                .source(ContactStage.PARSED)
                .target(ContactStage.ENRICHING)
                .event(ContactEvent.AGENT_ENRICH_START)
                .and()

                // --- 1. Enrich ---
                .withExternal()
                .source(ContactStage.ENRICHING)
                .target(ContactStage.ENRICHED)
                .event(ContactEvent.AGENT_ENRICH_COMPLETED)
                .action(queueNextStepAction) // 触发入队 AGENT_DEDUPLICATE_START
                .and()

                .withExternal()
                .source(ContactStage.ENRICHING)
                .target(ContactStage.ENRICH_FAILED)
                .event(ContactEvent.AGENT_ENRICH_FAILED)
                .and()

                // --- 2. Deduplicate ---
                .withExternal()
                .source(ContactStage.ENRICHED)
                .target(ContactStage.DEDUPLICATING)
                .event(ContactEvent.AGENT_DEDUPLICATE_START)
                .action(null) // 触发 DeduplicateAgent
                .and()

                .withExternal()
                .source(ContactStage.DEDUPLICATING)
                .target(ContactStage.DEDUPLICATED)
                .event(ContactEvent.AGENT_DEDUPLICATE_COMPLETED)
                .action(queueNextStepAction) // 触发入队 AGENT_VERIFY_START
                .and()

                .withExternal()
                .source(ContactStage.DEDUPLICATING)
                .target(ContactStage.DUPLICATED_DETECTED)
                .event(ContactEvent.AGENT_DUPLICATION_DETECTED)
                .and()

                // --- 3. Verify ---
                .withExternal()
                .source(ContactStage.DEDUPLICATED)
                .target(ContactStage.VERIFYING)
                .event(ContactEvent.AGENT_VERIFY_START)
                .action(queueNextStepAction) // (VerifyAgent 未实现, 暂用 queueNextStep)
                .and()

                .withExternal()
                .source(ContactStage.VERIFYING)
                .target(ContactStage.VERIFIED)
                .event(ContactEvent.AGENT_VERIFY_COMPLETED)
                .action(queueNextStepAction) // 触发入队 AGENT_GENERATE_START
                .and()

                .withExternal()
                .source(ContactStage.VERIFYING)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.AGENT_VERIFY_NO_EMAIL)
                .and()

                // --- 4. Generate ---
                .withExternal()
                .source(ContactStage.VERIFIED)
                .target(ContactStage.GENERATING)
                .event(ContactEvent.AGENT_GENERATE_START)
                .action(null) // 触发 GenerateAgent
                .and()

                .withExternal()
                .source(ContactStage.GENERATING)
                .target(ContactStage.GENERATED_PENDING)
                .event(ContactEvent.AGENT_GENERATE_COMPLETED)
                // (不需要 queueNextStep, 等待人工审批)
                .and()

                .withExternal()
                .source(ContactStage.GENERATING)
                .target(ContactStage.GENERATE_FAILED)
                .event(ContactEvent.AGENT_GENERATE_FAILED)
                .and()

                // --- 5. Schedule ---
                .withExternal()
                .source(ContactStage.GENERATED)
                .target(ContactStage.SCHEDULING)
                .event(ContactEvent.AGENT_SCHEDULE_START)
                .action(queueNextStepAction) // (ScheduleAgent 未实现, 暂用 queueNextStep)
                .and()

                .withExternal()
                .source(ContactStage.SCHEDULING)
                .target(ContactStage.SCHEDULED)
                .event(ContactEvent.AGENT_SCHEDULE_COMPLETED)
                .action(queueNextStepAction) // 触发入队 AGENT_SEND_START
                .and()

                .withExternal()
                .source(ContactStage.SCHEDULING)
                .target(ContactStage.GENERATED)
                .event(ContactEvent.AGENT_SCHEDULE_FAILED)
                .and()

                .withExternal()
                .source(ContactStage.SCHEDULED)
                .target(ContactStage.SCHEDULING)
                .event(ContactEvent.AGENT_RESCHEDULE)
                .action(queueNextStepAction) // (重试, 暂用 queueNextStep)
                .and()

                // --- 6. Send ---
                .withExternal()
                .source(ContactStage.SCHEDULED)
                .target(ContactStage.SENDING)
                .event(ContactEvent.AGENT_SEND_START)
                .action(queueNextStepAction) // (SendAgent 未实现, 暂用 queueNextStep)
                .and()

                .withExternal()
                .source(ContactStage.SENDING)
                .target(ContactStage.SENT)
                .event(ContactEvent.AGENT_SEND_COMPLETED)
                .action(queueNextStepAction) // 触发入队 AGENT_MONITOR_START (或 AGENT_GENERATE_NEXT)
                .and()

                .withExternal()
                .source(ContactStage.SENDING)
                .target(ContactStage.SEND_FAILED)
                .event(ContactEvent.AGENT_SEND_FAILED)
                .and()

                .withExternal()
                .source(ContactStage.SENT)
                .target(ContactStage.CONNECTED)
                .event(ContactEvent.AGENT_RECIPIENT_CONNECTED)
                .and()

                .withExternal()
                .source(ContactStage.SENT)
                .target(ContactStage.MONITORING)
                .event(ContactEvent.AGENT_MONITOR_START)
                .action(queueNextStepAction) // (MonitorAgent 未实现, 暂用 queueNextStep)
                .and()

                // (多轮邮件)
                .withExternal()
                .source(ContactStage.SENT)
                .target(ContactStage.GENERATING)
                .event(ContactEvent.AGENT_GENERATE_NEXT)
                .action(null) // 触发 GenerateAgent
                .and()

                .withExternal()
                .source(ContactStage.SEND_FAILED)
                .target(ContactStage.SCHEDULING)
                .event(ContactEvent.AGENT_RETRY_SCHEDULE)
                .action(queueNextStepAction) // (重试, 暂用 queueNextStep)
                .and()

                .withExternal()
                .source(ContactStage.SEND_FAILED)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.AGENT_SEND_TERMINATED)
                .and()

                .withExternal()
                .source(ContactStage.SEND_FAILED)
                .target(ContactStage.SCHEDULING)
                .event(ContactEvent.AGENT_RETRY_ALTERNATIVE)
                .action(queueNextStepAction) // (重试, 暂用 queueNextStep)
                .and()

                // ===================================================================
                // C. 人工恢复 / 操作事件
                // ===================================================================

                // --- 1. Enrich ---
                .withExternal()
                .source(ContactStage.ENRICH_FAILED)
                .target(ContactStage.ENRICHING)
                .event(ContactEvent.TASK_RETRY_ENRICH)
                .action(null) // 触发 EnrichAgent
                .and()

                .withExternal()
                .source(ContactStage.ENRICH_FAILED)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.TASK_ENRICH_ABORTED)
                .and()

                // --- 2. Deduplicate ---
                .withExternal()
                .source(ContactStage.DUPLICATED_DETECTED)
                .target(ContactStage.DEDUPLICATED)
                .event(ContactEvent.TASK_CONFIRM_NO_DUPLICATE)
                .action(queueNextStepAction) // 确认无重复 -> 触发入队 AGENT_VERIFY_START
                .and()

                // --- 4. Generate ---
                .withExternal()
                .source(ContactStage.GENERATED_PENDING)
                .target(ContactStage.GENERATING)
                .event(ContactEvent.TASK_REGENERATE_EMAIL)
                .action(null) // 触发 GenerateAgent
                .and()

                .withExternal()
                .source(ContactStage.GENERATE_FAILED)
                .target(ContactStage.GENERATING)
                .event(ContactEvent.TASK_RETRY_GENERATE)
                .action(null) // 触发 GenerateAgent
                .and()

                .withExternal()
                .source(ContactStage.GENERATED_PENDING)
                .target(ContactStage.GENERATED)
                .event(ContactEvent.TASK_APPROVE_EMAIL)
                .action(queueNextStepAction) // 批准 -> 触发入队 AGENT_SCHEDULE_START
                .and()

                .withExternal()
                .source(ContactStage.GENERATED_PENDING)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.TASK_ABORT_EMAIL)
                .and()

                .withExternal()
                .source(ContactStage.GENERATING)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.TASK_ABORT_GENERATE)
                .and()

                .withExternal()
                .source(ContactStage.GENERATED)
                .target(ContactStage.TERMINATED)
                .event(ContactEvent.TASK_STOP_OUTREACH)
                .and()

                // --- 7. Monitor ---
                .withExternal()
                .source(ContactStage.REPLY_RECEIVED)
                .target(ContactStage.DISMISSED)
                .event(ContactEvent.TASK_DISMISS_REPLY)
                .and()

                // --- 8. Contact Operation ---
                .withExternal()
                .source(ContactStage.TERMINATED)
                .target(ContactStage.PARSED)
                .event(ContactEvent.TASK_RESTART_OUTREACH)
                .and()

                .withExternal()
                .source(ContactStage.TERMINATED)
                .target(ContactStage.ENRICHING)
                .event(ContactEvent.EXTERNAL_SENDER_ADDED)
                .action(null); // 触发 EnrichAgent
    }
}

