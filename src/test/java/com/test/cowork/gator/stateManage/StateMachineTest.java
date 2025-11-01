package com.test.cowork.gator.stateManage;

import com.test.cowork.gator.generate.entity.ContactStageEntity;
import com.test.cowork.gator.generate.entity.GatorContactEntity;
import com.test.cowork.gator.generate.service.IContactStageService;
import com.test.cowork.gator.generate.service.IGatorContactService;
import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.ContactStage;
import com.test.cowork.gator.stateManage.service.StateMachineService;
import lombok.extern.slf4j.Slf4j;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.junit4.SpringRunner;

import static org.junit.Assert.assertTrue;

/**
 * 状态机测试用例
 * 
 * 注意：由于原代码依赖了IGatorContactService和IContactStageService，
 * 且没有提供这些依赖的实现或Mock，这里的测试将侧重于状态机本身的配置和转换逻辑。
 * 
 * 为了模拟真实的运行环境，我们直接使用 StateMachineFactory 创建状态机实例进行测试。
 */
@Slf4j
@RunWith(SpringRunner.class)
@SpringBootTest
public class StateMachineTest {

    @Autowired
    private StateMachineService stateMachineService;

    @Autowired
    private IGatorContactService gatorContactService;

    @Autowired
    private IContactStageService contactStageService;

    private static final Long TEST_CONTACT_ID = 640647991081922641L;

    @Before
    public void setup() {
        // 初始化测试数据
        GatorContactEntity contact = new GatorContactEntity();
        contact.setContactId(TEST_CONTACT_ID);
        gatorContactService.save(contact);

        ContactStageEntity stage = new ContactStageEntity();
        stage.setContactId(TEST_CONTACT_ID);
        stage.setCurrentStage(ContactStage.PARSED.name());
        contactStageService.save(stage);
    }

    /**
     * 辅助方法：发送事件并等待转换完成
     */


    /**
     * 辅助方法：获取当前叶子状态
     */
    private String getCurrentStage() {
        return contactStageService.getByContactId(TEST_CONTACT_ID).getCurrentStage();
    }

    /**
     * 测试状态机从 PARSED 状态开始，完整跑完 AI 自动化流程
     * PARSED -> ENRICHING -> ENRICHED -> DEDUPLICATING -> DEDUPLICATED -> VERIFYING -> VERIFIED -> GENERATING -> GENERATED_PENDING
     */
    @Test
    public void testFullAITransitionFlow() {
        log.info("--- 开始测试：完整 AI 自动化流程 ---");

        assertTrue("初始状态应为 PARSED", getCurrentStage().equals(ContactStage.PARSED.name()));

        // 2. PARSED -> ENRICHING
        assertTrue("事件 AGENT_ENRICH_START 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_ENRICH_START));
        assertTrue("当前状态应为 ENRICHING", getCurrentStage().equals(ContactStage.ENRICHING.name()));

        // 3. ENRICHING -> ENRICHED
        assertTrue("事件 AGENT_ENRICH_COMPLETED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_ENRICH_COMPLETED));
        assertTrue("当前状态应为 ENRICHED", getCurrentStage().equals(ContactStage.ENRICHED.name()));

        // 4. ENRICHED -> DEDUPLICATING
        assertTrue("事件 AGENT_DEDUPLICATE_START 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_DEDUPLICATE_START));
        assertTrue("当前状态应为 DEDUPLICATING", getCurrentStage().equals(ContactStage.DEDUPLICATING.name()));

        // 5. DEDUPLICATING -> DEDUPLICATED
        assertTrue("事件 AGENT_DEDUPLICATE_COMPLETED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_DEDUPLICATE_COMPLETED));
        assertTrue("当前状态应为 DEDUPLICATED", getCurrentStage().equals(ContactStage.DEDUPLICATED.name()));

        // 6. DEDUPLICATED -> VERIFYING
        assertTrue("事件 AGENT_VERIFY_START 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_VERIFY_START));
        assertTrue("当前状态应为 VERIFYING", getCurrentStage().equals(ContactStage.VERIFYING.name()));

        // 7. VERIFYING -> VERIFIED
        assertTrue("事件 AGENT_VERIFY_COMPLETED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_VERIFY_COMPLETED));
        assertTrue("当前状态应为 VERIFIED", getCurrentStage().equals(ContactStage.VERIFIED.name()));

        // 8. VERIFIED -> GENERATING
        assertTrue("事件 AGENT_GENERATE_START 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_GENERATE_START));
        assertTrue("当前状态应为 GENERATING", getCurrentStage().equals(ContactStage.GENERATING.name()));

        // 9. GENERATING -> GENERATED_PENDING
        assertTrue("事件 AGENT_GENERATE_COMPLETED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_GENERATE_COMPLETED));
        assertTrue("当前状态应为 GENERATED_PENDING", getCurrentStage().equals(ContactStage.GENERATED_PENDING.name()));

        log.info("--- 测试结束：完整 AI 自动化流程成功 ---");
    }

    /**
     * 测试全局高优先级事件：从任意子状态跳转到 REPLY_RECEIVED
     */
    @Test
    public void testGlobalReplyReceivedTransition() {
        log.info("--- 开始测试：全局事件 EXTERNAL_REPLY_RECEIVED ---");

        // 1. 设置初始状态为 DEDUPLICATING
        ContactStageEntity stage = contactStageService.getByContactId(TEST_CONTACT_ID);
        stage.setCurrentStage(ContactStage.DEDUPLICATING.name());
        contactStageService.save(stage);
        assertTrue("初始状态应为 DEDUPLICATING", getCurrentStage().equals(ContactStage.DEDUPLICATING.name()));

        // 2. DEDUPLICATING -> REPLY_RECEIVED (通过父状态 ACTIVE_CONTACT 上的全局转换)
        assertTrue("事件 EXTERNAL_REPLY_RECEIVED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.EXTERNAL_REPLY_RECEIVED));
        assertTrue("当前状态应为 REPLY_RECEIVED", getCurrentStage().equals(ContactStage.REPLY_RECEIVED.name()));

        log.info("--- 测试结束：全局事件 EXTERNAL_REPLY_RECEIVED 成功 ---");
    }

    /**
     * 测试失败路径：ENRICHING -> ENRICH_FAILED
     */
    @Test
    public void testEnrichFailedTransition() {
        log.info("--- 开始测试：失败路径 ENRICHING -> ENRICH_FAILED ---");

        // 1. 设置初始状态为 ENRICHING
        ContactStageEntity stage = contactStageService.getByContactId(TEST_CONTACT_ID);
        stage.setCurrentStage(ContactStage.ENRICHING.name());
        contactStageService.save(stage);
        assertTrue("初始状态应为 ENRICHING", getCurrentStage().equals(ContactStage.ENRICHING.name()));

        // 2. ENRICHING -> ENRICH_FAILED
        assertTrue("事件 AGENT_ENRICH_FAILED 应被接受", stateMachineService.sendEvent(TEST_CONTACT_ID, ContactEvent.AGENT_ENRICH_FAILED));
        assertTrue("当前状态应为 ENRICH_FAILED", getCurrentStage().equals(ContactStage.ENRICH_FAILED.name()));

        log.info("--- 测试结束：失败路径 ENRICHING -> ENRICH_FAILED 成功 ---");
    }
}
