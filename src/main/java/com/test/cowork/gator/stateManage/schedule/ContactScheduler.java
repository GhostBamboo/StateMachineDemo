package com.test.cowork.gator.stateManage.schedule;

import com.test.cowork.gator.stateManage.config.QueueItem;
import com.test.cowork.gator.stateManage.service.ContactProcessor;
import com.test.cowork.gator.stateManage.service.ContactQueueService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * 联系人任务调度器
 * 
 * 职责：
 * 1. 定时从队列中取出任务
 * 2. 异步派发给ContactProcessor处理
 */
@Slf4j
@Service
public class ContactScheduler {
    
    @Autowired
    private ContactQueueService queueService;
    
    @Autowired
    private ContactProcessor contactProcessor;
    
    /**
     * 定时调度任务（每100ms执行一次）
     */
//    @Scheduled(fixedDelay = 100)
    public void schedule() {

        // 1. 从队列中取出任务
        QueueItem item = queueService.lPop();
        
        if (item == null) {
            // 队列为空，跳过
            return;
        }
        
        log.debug("调度器取出任务: contactId={}, event={}", item.getContactId(), item.getEvent());
        
        // 异步派发给ContactProcessor处理
        contactProcessor.process(item);
    }
}

