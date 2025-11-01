package com.test.cowork.gator.stateManage.action;

import com.test.cowork.gator.stateManage.config.ContactEvent;
import com.test.cowork.gator.stateManage.config.ContactStage;
import com.test.cowork.gator.stateManage.service.ContactQueueService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.statemachine.StateContext;
import org.springframework.statemachine.action.Action;
import org.springframework.stereotype.Component;

/**
 * @author chenhuan
 * @date 2025-10-29 14:45
 **/
@Component
@Slf4j
public class QueueNextStepAction implements Action<ContactStage, ContactEvent> {


    @Autowired
    private ContactQueueService queueService;

    @Override
    public void execute(StateContext<ContactStage, ContactEvent> context) {
        Long contactId = (Long) context.getMessageHeader("contactId");
        ContactStage targetStatus = context.getTarget().getId();
        ContactEvent nextEvent = determineNextEvent(targetStatus);

        if (contactId != null && nextEvent != null) {
            log.info("状态 {} 完成, 准备入队下一步 [{}]: contactId={}",
                    targetStatus, nextEvent, contactId);
            queueService.rPush(contactId, nextEvent);
        }
    }

    private ContactEvent determineNextEvent(ContactStage status) {
        switch (status) {
            case ENRICHED:
                return ContactEvent.AGENT_DEDUPLICATE_START;
            case DEDUPLICATED:
                return ContactEvent.AGENT_VERIFY_START;
            case VERIFIED:
                return ContactEvent.AGENT_GENERATE_START;
            case GENERATED:
                return ContactEvent.AGENT_SCHEDULE_START;
            default:
                return null;
        }
    }
}