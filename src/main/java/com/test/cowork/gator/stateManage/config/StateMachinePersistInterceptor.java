package com.test.cowork.gator.stateManage.config;

import com.test.cowork.gator.generate.entity.GatorContactEntity;
import com.test.cowork.gator.generate.service.IGatorContactService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.Message;
import org.springframework.statemachine.StateMachine;
import org.springframework.statemachine.state.State;
import org.springframework.statemachine.support.StateMachineInterceptorAdapter;
import org.springframework.statemachine.transition.Transition;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;

/**
 * 状态机持久化拦截器
 *
 * 统一处理状态变更的持久化逻辑，业务方无需关心状态如何入库
 */
@Slf4j
@Component
public class StateMachinePersistInterceptor extends StateMachineInterceptorAdapter<ContactStage, ContactEvent> {

    @Autowired
    private IGatorContactService contactService;

    /**
     * 使用 ThreadLocal 存储 pre-state，用于在 post-state 中获取 fromStatus
     */
    private final ThreadLocal<ContactStage> fromState = new ThreadLocal<>();

    /**
     * 在状态变更 *之前* 触发
     *
     * 此时 stateMachine.getState() 仍然是 'fromStatus'
     */
    @Override
    public void preStateChange(State<ContactStage, ContactEvent> state,
                               Message<ContactEvent> message,
                               Transition<ContactStage, ContactEvent> transition,
                               StateMachine<ContactStage, ContactEvent> stateMachine,
                               StateMachine<ContactStage, ContactEvent> rootStateMachine) {

        // 1. 获取当前状态机中的叶子状态
        ContactStage currentLeafState = getLeafState(stateMachine);

        // 2. 存入 ThreadLocal
        if (currentLeafState != null) {
            fromState.set(currentLeafState);
        } else {
            // 如果状态机还未启动或处于初始状态，可能为null
            fromState.remove();
        }
    }

    /**
     * 在状态变更 *之后* 触发
     *
     * 此时 stateMachine.getState() 已经是 'toStatus'
     */
    @Override
    @Transactional
    public void postStateChange(State<ContactStage, ContactEvent> state,
                                Message<ContactEvent> message,
                                Transition<ContactStage, ContactEvent> transition,
                                StateMachine<ContactStage, ContactEvent> stateMachine,
                                StateMachine<ContactStage, ContactEvent> rootStateMachine) {

        // 1. 从 ThreadLocal 取出 fromStatus 并清理
        ContactStage fromStatus = fromState.get();
        fromState.remove();

        if (message == null) {
            log.warn("状态机拦截器收到空消息，跳过持久化。");
            return;
        }

        Long contactId = message.getHeaders().get("contactId", Long.class);
        if (contactId == null) {
            log.debug("消息头中缺少contactId，跳过持久化。");
            return;
        }

        // 2. 获取 'toStatus' (从 *已转换完* 的状态机实例中获取)
        ContactStage toStatus = getLeafState(stateMachine);
        ContactEvent event = message.getPayload();

        // 3. ✅ 跳过父状态和相同状态
        // (toStatus == ContactStage.ACTIVE_CONTACT 这一判断是防止持久化到父状态)
        if (fromStatus == toStatus ||
                toStatus == ContactStage.ACTIVE_CONTACT ||
                toStatus == null) {
            log.debug("跳过父状态或相同状态: contactId={}, {} -> {}",
                    contactId, fromStatus, toStatus);
            return;
        }

        log.info("拦截器捕获状态转换: contactId={}, {} -> {}, event={}",
                contactId, fromStatus, toStatus, event);

        persistStateChange(contactId, fromStatus, toStatus, event);
    }

    /**
     * * 从 StateMachine 实例中获取 *当前* 的状态链，并返回最后一个（即叶子状态）
     */
    private ContactStage getLeafState(StateMachine<ContactStage, ContactEvent> stateMachine) {
        if (stateMachine == null || stateMachine.getState() == null) {
            return null;
        }

        Collection<ContactStage> stateIds = stateMachine.getState().getIds();

        if (stateIds == null || stateIds.isEmpty()) {
            return null;
        }

        // 状态链 (stateIds) 是一个有序集合，例如 [ACTIVE_CONTACT, PARSED]
        // 我们需要的是最后一个元素 (PARSED)
        return stateIds.stream()
                .reduce((first, second) -> second)
                .orElse(null);
    }

    @Transactional
    public void persistStateChange(Long contactId, ContactStage fromStatus,
                                   ContactStage toStatus, ContactEvent event) {
        try {
            // 1. 更新联系人状态
            GatorContactEntity contact = contactService.getById(contactId);
            if (contact == null) {
                log.error("联系人不存在，无法持久化状态: contactId={}", contactId);
                return;
            }

            //todo: 临时使用toStatus.name()，后续改为实际状态字段

            // 示例：假设您有一个 setStatus 方法
            // contact.setStatus(toStatus.name());

            contactService.save(contact);

            log.info("状态已持久化到数据库: contactId={}, status={}, updatedAt={}",
                    contact.getId(), toStatus.name(), contact.getUpdateTime());

            // 2. 记录状态变更历史
//            saveStatusHistory(contactId, contact.getUserId(), fromStatus, toStatus, event);

        } catch (Exception e) {
            log.error("持久化状态变更失败: contactId={}, {} -> {}",
                    contactId, fromStatus, toStatus, e);
            throw e;
        }
    }

}