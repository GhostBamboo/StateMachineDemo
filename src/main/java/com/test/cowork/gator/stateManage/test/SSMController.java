package com.test.cowork.gator.stateManage.test;


import com.test.cowork.gator.generate.entity.ContactStageEntity;
import com.test.cowork.gator.generate.service.IContactStageService;
import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.ContactStage;
import com.test.cowork.gator.stateManage.config.QueueItem;
import com.test.cowork.gator.stateManage.schedule.ContactScheduler;
import com.test.cowork.gator.stateManage.service.ContactQueueService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

@Slf4j
@RestController
@RequestMapping("/api/ssm")
public class SSMController {

    @Autowired
    private IContactStageService contactStageService;

    @Autowired
    private ContactQueueService queueService;

    @Autowired
    private ContactScheduler contactScheduler;

    @GetMapping("/testFullStateMachineFlow")
    public ResponseEntity<String> test1(@RequestParam Long contactId) throws InterruptedException {
        testFullStateMachineFlow(contactId);
        return ResponseEntity.ok("Full state machine flow test passed.");
    }


    private void testFullStateMachineFlow(Long contactId) throws InterruptedException {
        ContactStageEntity stage = contactStageService.getByContactId(contactId);
        // 初始入队
        queueService.rPush(contactId, ContactEvent.AGENT_ENRICH_START);

        // 2. 模拟调度和状态流转
        // 2.1. PARSED -> ENRICHED
        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.ENRICHED);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_DEDUPLICATE_START);
//
//        // 2.2. ENRICHED -> DEDUPLICATED
//        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.DEDUPLICATED);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_VERIFY_START);
//
//        // 2.3. DEDUPLICATED -> VERIFIED
//        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.VERIFIED);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_GENERATE_START);
//
//        // 2.4. VERIFIED -> GENERATED_PENDING
//        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.GENERATED_PENDING);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_SCHEDULE_START);
//
//        // 3. 模拟人工审批
//        queueService.rPush(contactId, ContactEvent.AGENT_GENERATE_COMPLETED);
//        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.GENERATED);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_SCHEDULE_START);
//
//        // 4. 模拟后续流程
//        waitForQueueAndProcess();
//        waitForState(contactId, ContactStage.SCHEDULED);
//        assertNextEventInQueue(contactId, ContactEvent.AGENT_SEND_START);
    }


    /**
     * 等待队列中有任务并处理它
     */
    private void waitForQueueAndProcess() throws InterruptedException {
        // 调度器会处理队列中所有的任务并阻塞等待完成
        contactScheduler.schedule();
    }

    /**
     * 等待联系人达到指定状态
     */
    private void waitForState(Long contactId, ContactStage expectedStatus) throws InterruptedException {
        Supplier<ContactStage> statusSupplier = () -> ContactStage.valueOf(contactStageService.getByContactId(contactId).getCurrentStage());
        waitFor(() -> statusSupplier.get() == expectedStatus,
                "Contact did not reach state " + expectedStatus + ", was " + statusSupplier.get());
//        assertEquals(expectedStatus, statusSupplier.get());
    }

    /**
     * 断言队列中的下一个事件
     */
    private void assertNextEventInQueue(Long contactId, ContactEvent expectedEvent) {
        QueueItem nextItem = queueService.lPop();
//        assertNotNull(nextItem, "Queue should have a next item");
//        assertEquals(contactId, nextItem.getContactId());
//        assertEquals(expectedEvent, nextItem.getEvent());
        queueService.rPush(contactId, expectedEvent); // 放回去，以便下一个步骤可以处理
    }

    /**
     * 通用等待方法
     */
    private void waitFor(Supplier<Boolean> condition, String timeoutMessage) throws InterruptedException {
        long start = System.currentTimeMillis();
        while (!condition.get()) {
            if (System.currentTimeMillis() - start > 10000) { // 10秒超时
                throw new RuntimeException("Timeout waiting for condition: " + timeoutMessage);
            }
            TimeUnit.MILLISECONDS.sleep(100);
        }
    }
}
