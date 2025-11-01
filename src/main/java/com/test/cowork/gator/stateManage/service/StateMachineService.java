package com.test.cowork.gator.stateManage.service;


import com.test.cowork.gator.generate.entity.ContactStageEntity;
import com.test.cowork.gator.generate.entity.GatorContactEntity;
import com.test.cowork.gator.generate.service.IContactStageService;
import com.test.cowork.gator.generate.service.IGatorContactService;
import com.test.cowork.gator.stateManage.config.StateMachinePersistInterceptor;
import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.ContactStage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.StateMachineEventResult;
import org.springframework.statemachine.config.StateMachineFactory;
import org.springframework.statemachine.state.State;
import org.springframework.statemachine.support.DefaultStateMachineContext;
import org.springframework.statemachine.transition.Transition;
import org.springframework.stereotype.Service;

import java.util.Collection;
import java.util.List;

/**
 * 状态机服务
 * <p>
 * 职责：
 * 1. 管理状态机实例的创建和生命周期
 * 2. 发送事件触发状态转换
 * 3. 注册持久化拦截器
 */
@Slf4j
@Service
public class StateMachineService {

    @Autowired
    private StateMachineFactory<ContactStage, ContactEvent> stateMachineFactory;

    @Autowired
    private IGatorContactService contactService;

    @Autowired
    private IContactStageService stageService;

    @Autowired
    private StateMachinePersistInterceptor persistInterceptor;

    /**
     * 获取状态机实例（含拦截器注册和状态恢复）
     *
     * @param contactId 联系人ID
     * @return 状态机实例
     */
    private StateMachine<ContactStage, ContactEvent> getStateMachine(Long contactId, ContactStage currentStage) {

        //  创建状态机实例（使用唯一ID）
        String machineId = "contact-sm-" + contactId + "-" + System.currentTimeMillis();
        StateMachine<ContactStage, ContactEvent> stateMachine = stateMachineFactory.getStateMachine(machineId);

        ContactStage parentState = ContactStage.getParentState(currentStage);

        // 配置状态机（注册拦截器 + 恢复状态）
        stateMachine.getStateMachineAccessor()
                .doWithAllRegions(accessor -> {
                    // 3.1 添加持久化拦截器
                    accessor.addStateMachineInterceptor(persistInterceptor);

	                    // 3.2 恢复到数据库中的状态
	                    // 对于分层状态机，直接重置到叶子状态即可，SSM 会自动激活父状态。
	                    log.info("🔄 重置状态机到目标状态: {}", currentStage);
	                    DefaultStateMachineContext<ContactStage, ContactEvent> context =
	                            new DefaultStateMachineContext<>(currentStage, null, null, null);
	                    accessor.resetStateMachineReactively(context).block();
	                });
	
	        // 4. 启动状态机 (SSM 3.x 推荐在 reset 之后立即启动)
	        stateMachine.startReactively().block();
	
	        log.info("状态机已启动: machineId={}, currentStage={}", machineId, currentStage);
	
	        // 🔍 详细诊断当前状态
	        State<ContactStage, ContactEvent> state = stateMachine.getState();
	        Collection<ContactStage> stateIds = state.getIds();
	
	        log.info("✅ 重置完成: 状态链={}", stateIds);
	
	        // 确保包含目标状态
	        if (!stateIds.contains(currentStage)) {
	            throw new RuntimeException(
	                    String.format("状态恢复失败: 期望包含 %s, 实际状态链 %s",
	                            currentStage, stateIds)
	            );
	        }
	
	        return stateMachine;
	    }


    /**
     * 发送事件触发状态转换
     *
     * @param contactId 联系人ID
     * @param event     事件
     * @return 是否成功
     */
    public boolean sendEvent(Long contactId, ContactEvent event) {
        log.info("准备发送事件: contactId={}, event={}", contactId, event);
        // 1. 从数据库加载联系人当前状态
        GatorContactEntity contact = contactService.getByContactId(contactId);
        ContactStageEntity stageEntity = stageService.getByContactId(contactId);
        if (contact == null || stageEntity == null) {
            throw new IllegalArgumentException("联系人不存在: contactId=" + contactId);
        }

        ContactStage currentStage = ContactStage.valueOf(stageEntity.getCurrentStage());
        log.info("加载联系人状态: contactId={}, currentStage={}", contactId, currentStage);

        StateMachine<ContactStage, ContactEvent> stateMachine = null;

        try {
            // 1. 获取配置好的状态机实例
            stateMachine = getStateMachine(contactId, currentStage);
            
            // 诊断状态机（现在只在这里调用一次）
            diagnoseStateMachine(stateMachine);

            // 2. 获取当前状态（用于日志）
            ContactStage beforeStage = getCurrentLeafState(stateMachine);

            log.info("📍 当前叶子状态: contactId={}, beforeStage={}", contactId, beforeStage);

            // 3. 构建消息（携带contactId）
            Message<ContactEvent> message = MessageBuilder
                    .withPayload(event)
                    .setHeader("contactId", contactId)
                    .build();

            // 4. 发送事件（使用响应式API）
            // Spring Statemachine 3.x 版本中，sendEvent 返回 Flux<StateMachineEventResult>
            // 必须 block 才能等待事件处理完成
            List<StateMachineEventResult<ContactStage, ContactEvent>> results = stateMachine.sendEvent(reactor.core.publisher.Mono.just(message)).collectList().block();
            
            if (results == null || results.isEmpty()) {
                log.error("事件发送返回空结果: contactId={}, event={}", contactId, event);
                return false;
            }
            
            StateMachineEventResult<ContactStage, ContactEvent> result = results.get(0);

            if (result == null) {
                log.error("事件发送返回空结果: contactId={}, event={}", contactId, event);
                return false;
            }

            // 5. 判断事件是否被接受
            boolean accepted = result.getResultType() == StateMachineEventResult.ResultType.ACCEPTED;

            if (accepted) {
                // 确保状态机有时间完成转换（对于异步状态机很重要）
                try {
                    Thread.sleep(100);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                ContactStage newStage = getCurrentLeafState(stateMachine);
                log.info("✅ 事件发送成功: {} -> {}", currentStage, newStage);
            } else {
                log.warn("❌ 事件被拒绝: contactId={}, event={}, currentStage={}, resultType={}",
                        contactId, event, beforeStage, result.getResultType());
            }

            return accepted;

        } catch (Exception e) {
            log.error("发送事件异常: contactId={}, event={}", contactId, event, e);
            return false;

        } finally {
            // 6. 清理状态机实例
            if (stateMachine != null) {
                try {
                    stateMachine.stopReactively().block();
                    log.info("状态机已停止: contactId={}", contactId);
                } catch (Exception e) {
                    log.warn("停止状态机失败: contactId={}", contactId, e);
                }
            }
        }
    }

    /**
     * 诊断当前状态和可用转换
     */
    public void diagnoseStateMachine(StateMachine<ContactStage, ContactEvent> stateMachine) {
        log.info("🔍 状态机诊断开始...");
        log.info("📍 当前状态: {}", stateMachine.getState().getIds());

            Collection<Transition<ContactStage, ContactEvent>> transitions =
                    stateMachine.getTransitions();

            log.info("📋 所有转换规则数量: {}", transitions.size());

            // 打印所有从当前状态出发的转换
            ContactStage leafState = getCurrentLeafState(stateMachine);

            transitions.stream()
                    .filter(t -> t.getSource() != null
                            && t.getSource().getId().equals(leafState))
                    .forEach(t -> {
                        log.info("✅ 可用转换: {} --[{}]--> {}",
                                t.getSource().getId(),
                                t.getTrigger() != null ? t.getTrigger().getEvent() : "无事件",
                                t.getTarget() != null ? t.getTarget().getId() : "无目标");
                    });

            // 检查是否存在 AGENT_ENRICH_START 事件的转换
            boolean hasEnrichTransition = transitions.stream()
                    .anyMatch(t -> t.getTrigger() != null
                            && t.getTrigger().getEvent() == ContactEvent.AGENT_ENRICH_START
                            && t.getSource() != null
                            && t.getSource().getId().equals(leafState));

            log.info("❓ 是否存在 AGENT_ENRICH_START 转换: {}", hasEnrichTransition);
        }

    /**
     * 获取当前叶子状态（排除父状态）
     */
    private ContactStage getCurrentLeafState(StateMachine<ContactStage, ContactEvent> stateMachine) {
        Collection<ContactStage> stateIds = stateMachine.getState().getIds();

        if (stateIds.isEmpty()) {
            throw new IllegalStateException("状态机没有活跃状态");
        }
        // 如果只有一个状态，直接返回
        if (stateIds.size() == 1) {
            return stateIds.iterator().next();
        }

        // 返回最后一个状态（子状态）
        return stateIds.stream()
                .reduce((first, second) -> second)
                .orElseThrow(() -> new IllegalStateException("无法获取当前状态"));
    }

    /**
     * 批量发送事件（用于队列消费等场景）
     *
     * @param contactId 联系人ID
     * @param events    事件列表
     * @return 成功的事件数量
     */
    public int sendEvents(Long contactId, List<ContactEvent> events) {
        if (events == null || events.isEmpty()) {
            log.warn("事件列表为空: contactId={}", contactId);
            return 0;
        }

        log.info("批量发送事件: contactId={}, events={}", contactId, events);

        int successCount = 0;
        for (ContactEvent event : events) {
            if (sendEvent(contactId, event)) {
                successCount++;
            } else {
                log.error("批量发送中断，事件失败: contactId={}, event={}", contactId, event);
                break; // 某个事件失败则中断
            }
        }

        log.info("批量发送完成: contactId={}, total={}, success={}",
                contactId, events.size(), successCount);

        return successCount;
    }


    /**
     * 检查是否可以执行某个事件
     *
     * @param contactId 联系人ID
     * @param event     事件
     * @return 是否可以执行
     */
    public boolean canSendEvent(Long contactId,ContactStage contactStage,ContactEvent event) {
        StateMachine<ContactStage, ContactEvent> stateMachine = null;

        try {
            stateMachine = getStateMachine(contactId, contactStage);

            // 检查当前状态是否接受该事件
            Collection<Transition<ContactStage, ContactEvent>> transitions =
                    stateMachine.getTransitions();

            ContactStage currentStage = stateMachine.getState() != null
                    ? stateMachine.getState().getId()
                    : null;

            for (Transition<ContactStage, ContactEvent> transition : transitions) {
                if (transition.getTrigger() != null
                        && transition.getTrigger().getEvent().equals(event)
                        && transition.getSource() != null
                        && transition.getSource().getId().equals(currentStage)) {
                    return true;
                }
            }

            return false;

        } catch (Exception e) {
            log.error("检查事件失败: contactId={}, event={}", contactId, event, e);
            return false;

        } finally {
            if (stateMachine != null) {
                try {
                    stateMachine.stopReactively().block();
                } catch (Exception e) {
                    log.warn("停止状态机失败: contactId={}", contactId, e);
                }
            }
        }
    }

    /**
     * 获取当前状态可以执行的事件列表
     *
     * @param contactId 联系人ID
     * @param event 事件
     * @return 是否可以发送
     */
    public boolean canSendEvent(Long contactId, ContactEvent event) {
        // 1. 从数据库加载联系人当前状态
        ContactStageEntity stageEntity = stageService.getByContactId(contactId);
        if (stageEntity == null) {
            log.warn("联系人状态记录不存在: contactId={}", contactId);
            return false;
        }
        ContactStage currentStage = ContactStage.valueOf(stageEntity.getCurrentStage());
        
        StateMachine<ContactStage, ContactEvent> stateMachine = null;

        try {
            stateMachine = getStateMachine(contactId, currentStage);
            
            // 2. 获取所有转换
            Collection<Transition<ContactStage, ContactEvent>> transitions = stateMachine.getTransitions();

            // 3. 检查当前状态是否接受该事件
            // 简化逻辑：只要存在从当前状态出发，事件为 event 的转换，就认为可以发送
            return transitions.stream()
                    .anyMatch(t -> t.getTrigger() != null
                            && t.getTrigger().getEvent() == event
                            && t.getSource() != null
                            && t.getSource().getId().equals(currentStage));

        } catch (Exception e) {
            log.error("检查是否可发送事件异常: contactId={}, event={}", contactId, event, e);
            return false;
        } finally {
            // 6. 清理状态机实例
            if (stateMachine != null) {
                try {
                    stateMachine.stopReactively().block();
                } catch (Exception e) {
                    log.warn("停止状态机失败: contactId={}", contactId, e);
                }
            }
        }
    }
}
