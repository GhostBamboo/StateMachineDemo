package com.test.cowork.gator.stateManage.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.test.cowork.gator.generate.entity.ContactStageEntity;
import com.test.cowork.gator.generate.entity.GatorContactEntity;
import com.test.cowork.gator.generate.service.IContactStageService;
import com.test.cowork.gator.generate.service.IGatorContactService;
import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.ContactStage;
import com.test.cowork.gator.stateManage.config.QueueItem;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RSemaphore;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 联系人任务处理器
 * <p>
 * 职责：
 * 1. 从队列中取出任务后，异步处理
 * 2. 实现"user + stage 并发为1"的并发控制
 * 3. 获取锁失败时，将任务放回队尾
 * 4. 委托 StateMachineService 执行状态转换
 */
@Slf4j
@Service
public class ContactProcessor {

    @Autowired
    private RedissonClient redissonClient;

    @Autowired
    private IGatorContactService contactService;

    @Autowired
    private IContactStageService stageService;

    @Autowired
    private ContactQueueService queueService;

    @Autowired
    private StateMachineService stateMachineService;

    /**
     * 信号量锁超时时间（毫秒）
     */
    private static final long SEMAPHORE_TIMEOUT_MS = 1000;

    /**
     * 最大重试次数
     */
    private static final int MAX_RETRIES = 3;

    /**
     * 异步处理联系人任务
     *
     * @param queueItem 队列项，包含联系人ID和要发送的事件
     */
    @Async("contactProcessorExecutor")
    public void process(QueueItem queueItem) {

        //重试次数检查 ---
        if (queueItem.getRetryCount() >= MAX_RETRIES) {
            log.error("任务达到最大重试次数，移至死信队列: contactId={}, event={}, retries={}",
                    queueItem.getContactId(), queueItem.getEvent(), queueItem.getRetryCount());
            queueService.moveToDlq(queueItem);
            return;
        }

        Long contactId = queueItem.getContactId();
        ContactEvent event = queueItem.getEvent();

        log.info("📥 开始处理任务: contactId={}, event={}", contactId, event);

        // 1. 加载联系人数据
        GatorContactEntity contact = loadContact(contactId);
        if (contact == null) {
            log.error("❌ 联系人不存在，跳过任务: contactId={}", contactId);
            return;
        }

        // 2. 获取当前阶段
        ContactStage currentStage = getCurrentStage(contactId);
        if (currentStage == null) {
            log.error("❌ 无法获取联系人状态，跳过任务: contactId={}", contactId);
            return;
        }

        log.debug("当前状态: contactId={}, stage={}", contactId, currentStage);

        // 3. 构建并发控制的key：user + stage
        String stage = determineStage(currentStage);
        String semaphoreKey = buildSemaphoreKey(contact.getUserId(), stage);

        // 4. 执行任务（带并发控制）
        processWithConcurrencyControl(queueItem, semaphoreKey);
    }

    /**
     * 加载联系人实体
     *
     * @param contactId 联系人ID
     * @return 联系人实体，不存在返回null
     */
    private GatorContactEntity loadContact(Long contactId) {
        try {
            return contactService.getOne(new LambdaQueryWrapper<GatorContactEntity>()
                    .eq(GatorContactEntity::getContactId, contactId));
        } catch (Exception e) {
            log.error("加载联系人失败: contactId={}", contactId, e);
            return null;
        }
    }

    /**
     * 获取联系人当前状态
     *
     * @param contactId 联系人ID
     * @return 当前状态，不存在返回null
     */
    private ContactStage getCurrentStage(Long contactId) {
        try {
            ContactStageEntity stageEntity = stageService.getOne(
                    new LambdaQueryWrapper<ContactStageEntity>()
                            .eq(ContactStageEntity::getContactId, contactId)
            );

            if (stageEntity == null) {
                log.warn("联系人状态记录不存在: contactId={}", contactId);
                return null;
            }

            String stageStr = stageEntity.getCurrentStage();
            if (stageStr == null || stageStr.trim().isEmpty()) {
                log.error("状态值非法: contactId={},stage:{}", contactId, stageStr);
                return null;
            }

            return ContactStage.valueOf(stageStr);
        } catch (IllegalArgumentException e) {
            log.error("状态枚举值非法: contactId={}", contactId, e);
            return null;
        } catch (Exception e) {
            log.error("获取联系人状态失败: contactId={}", contactId, e);
            return null;
        }
    }

    /**
     * 构建信号量Key
     *
     * @param userId 用户ID
     * @param stage  处理阶段
     * @return 信号量Key
     */
    private String buildSemaphoreKey(Long userId, String stage) {
        return String.format("contact:semaphore:%d:%s", userId, stage);
    }

    /**
     * 带并发控制地处理任务
     *
     * @param semaphoreKey 信号量Key
     */
    private void processWithConcurrencyControl(QueueItem queueItem, String semaphoreKey) {
        RSemaphore semaphore = redissonClient.getSemaphore(semaphoreKey);
        boolean acquired = false;
        if (!semaphore.isExists()) {
            semaphore.trySetPermits(1);
        }

        Long contactId = queueItem.getContactId();
        ContactEvent event = queueItem.getEvent();
        try {
            // 尝试获取信号量（并发控制）
            acquired = semaphore.tryAcquire();

            if (!acquired) {
                // 获取锁失败，将任务放回队尾
                log.warn("🔒 获取并发锁失败，任务放回队尾: contactId={}, semaphoreKey={}",
                        contactId, semaphoreKey);
                requeueTask(queueItem);
                return;
            }

            log.debug("✅ 成功获取并发锁: contactId={}, semaphoreKey={}", contactId, semaphoreKey);

            // 执行状态机转换（委托给 StateMachineService）
            executeStateMachineTransition(contactId, event);

        } catch (Exception e) {
            log.error("❌ 处理任务失败: contactId={}, event={}", contactId, event, e);
            handleTaskFailure(queueItem, e);
        } finally {
            // 释放信号量
            if (acquired) {
                try {
                    semaphore.release();
                    log.debug("🔓 释放并发锁: contactId={}, semaphoreKey={}", contactId, semaphoreKey);
                } catch (Exception e) {
                    log.error("释放信号量失败: contactId={}, semaphoreKey={}", contactId, semaphoreKey, e);
                }
            }
        }
    }

    /**
     * 执行状态机转换（委托给 StateMachineService）
     *
     * @param contactId 联系人ID
     * @param event     事件
     */
    private void executeStateMachineTransition(Long contactId, ContactEvent event) {
        log.debug("🔄 执行状态机转换: contactId={}, event={}", contactId, event);

        try {
            // 委托给 StateMachineService
            boolean success = stateMachineService.sendEvent(contactId, event);

            if (success) {
                log.info("✅ 状态机转换成功: contactId={}, event={}", contactId, event);
                // 可以在这里触发后续处理（如发送通知、记录审计日志等）
                onTransitionSuccess(contactId, event);
            } else {
                log.warn("⚠️ 状态机转换失败（事件被拒绝）: contactId={}, event={}", contactId, event);
                // 可以在这里处理转换失败的情况
                onTransitionRejected(contactId, event);
            }

        } catch (Exception e) {
            log.error("❌ 状态机转换异常: contactId={}, event={}", contactId, event, e);
            throw e; // 抛给外层处理
        }
    }

    /**
     * 将任务重新放回队列
     */
    private void requeueTask(QueueItem queueItem) {
        try {
            // 递增重试次数并使用 rPushItem
            queueItem.incrementRetryCount();
            queueService.rPushItem(queueItem);
            log.info("🔄 任务已重新入队: queueItem={}", queueItem);
        } catch (Exception e) {
            log.error("❌ 重新入队失败: queueItem={}", queueItem);
        }
    }

    /**
     * 处理任务失败
     *
     * @param e         异常
     */
    private void handleTaskFailure(QueueItem queueItem, Exception e) {
        // TODO: 根据业务需求决定：
        // 1. 重试：requeueTask(contactId, event);
        // 2. 记录失败日志到数据库
        // 3. 发送告警
        // 4. 标记联系人为失败状态

        log.error("任务处理失败，需要人工介入: queueItem={}", queueItem, e);

        // 示例：简单重试一次
        requeueTask(queueItem);
    }

    /**
     * 转换成功后的回调
     *
     * @param contactId 联系人ID
     * @param event     事件
     */
    private void onTransitionSuccess(Long contactId, ContactEvent event) {
        // TODO: 可以在这里实现：
        // 1. 发送MQ消息通知下游系统
        // 2. 记录审计日志
        // 3. 更新统计数据

        log.debug("转换成功回调: contactId={}, event={}", contactId, event);
    }

    /**
     * 转换被拒绝后的回调
     *
     * @param contactId 联系人ID
     * @param event     事件
     */
    private void onTransitionRejected(Long contactId, ContactEvent event) {
        // TODO: 可以在这里实现：
        // 1. 记录拒绝原因
        // 2. 发送告警
        // 3. 标记为需要人工处理

        log.debug("转换被拒绝回调: contactId={}, event={}", contactId, event);
    }

    /**
     * 根据当前状态确定处理阶段
     *
     * @param status 当前状态
     * @return 阶段名称
     */
    private String determineStage(ContactStage status) {
        if (status == null) {
            return "other";
        }

        switch (status) {
            case PARSED:
            case ENRICHING:
            case ENRICH_FAILED:
            case ENRICHED:
                return "enrich";

            case DEDUPLICATING:
            case DUPLICATED_DETECTED:
            case DEDUPLICATED:
                return "deduplicate";

            case VERIFYING:
            case VERIFIED:
                return "verify";

            case GENERATING:
            case GENERATE_FAILED:
            case GENERATED_PENDING:
            case GENERATED:
                return "generate";

            case SCHEDULING:
            case SCHEDULED:
                return "schedule";

            case SENDING:
            case SENT:
            case SEND_FAILED:
                return "send";

            case MONITORING:
            case CONNECTED:
                return "monitor";

            default:
                return "other";
        }
    }
}