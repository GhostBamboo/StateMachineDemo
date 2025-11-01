package com.test.cowork.gator.stateManage.service;

import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.QueueItem;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RList;
import org.redisson.api.RedissonClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 联系人队列服务
 * 
 * 职责：
 * 1. 管理基于Redis的联系人任务队列
 * 2. 提供优先级入队（LPUSH）和普通入队（RPUSH）
 * 3. 提供出队（LPOP）操作
 */
@Slf4j
@Service
public class ContactQueueService {

    
    private static final String QUEUE_KEY = "contact:queue";
    /**
     * 死信队列 (Dead-Letter Queue) Key
     */
    private static final String DLQ_KEY = "contact:dlq";
    
    @Autowired
    private RedissonClient redissonClient;
    
    /**
     * 优先入队（插入队列头部）
     * 用于人工操作触发的任务
     * 
     * @param contactId 联系人ID
     */
    public void lPush(Long contactId, ContactEvent event) {
        RList<QueueItem> queue = redissonClient.getList(QUEUE_KEY);
        QueueItem item = new QueueItem(contactId, event);
        queue.add(0, item);  // 插入到队列头部
        log.info("优先入队: contactId={}, event={}, queueSize={}", contactId, event, queue.size());
    }
    
    /**
     * 普通入队（插入队列尾部）
     * 用于AI自动化流程和重试任务
     * 
     * @param contactId 联系人ID
     */
    public void rPush(Long contactId, ContactEvent event) {
        RList<QueueItem> queue = redissonClient.getList(QUEUE_KEY);
        QueueItem item = new QueueItem(contactId, event);
        queue.add(item);// 插入到队列尾部
        log.info("普通入队: contactId={}, event={}, queueSize={}", contactId, event, queue.size());
    }

    /**
     * 将一个完整的 QueueItem 压回队列尾部（用于重试或并发锁失败）
     * 这个方法会保留现有的 retryCount
     */
    public void rPushItem(QueueItem item) {
        RList<QueueItem> queue = redissonClient.getList(QUEUE_KEY);
        queue.add(item);
        log.warn("任务放回队尾: contactId={}, event={}, retryCount={}, queueSize={}",
                item.getContactId(), item.getEvent(), item.getRetryCount(), queue.size());
    }
    
    /**
     * 出队（从队列头部取出）
     * 
     * @return 联系人ID，如果队列为空则返回null
     */
    public QueueItem lPop() {
        RList<QueueItem> queue = redissonClient.getList(QUEUE_KEY);
        
        if (queue.isEmpty()) {
            return null;
        }
        
        QueueItem item = queue.remove(0);  // 从队列头部取出
        log.debug("出队: contactId={}, event={}, remainingSize={}", item.getContactId(), item.getEvent(), queue.size());
        return item;
    }

    /**
     * 将任务移入死信队列 (DLQ)
     */
    public void moveToDlq(QueueItem item) {
        RList<QueueItem> dlq = redissonClient.getList(DLQ_KEY);
        dlq.add(item);
        log.error("任务移入死信队列: contactId={}, event={}, retryCount={}",
                item.getContactId(), item.getEvent(), item.getRetryCount());
    }
    
    /**
     * 获取队列大小
     * 
     * @return 队列中的任务数量
     */
    public int size() {
        RList<QueueItem> queue = redissonClient.getList(QUEUE_KEY);
        return queue.size();
    }
    
    /**
     * 清空队列
     */
    public void clear() {
        RList<Long> queue = redissonClient.getList(QUEUE_KEY);
        queue.clear();
        log.info("队列已清空");
    }
}

