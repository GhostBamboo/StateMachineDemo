package com.test.cowork.gator.stateManage.config;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class QueueItem implements Serializable {
    private Long contactId;
    private ContactEvent event;
    /**
     * 重试次数
     */
    private int retryCount = 0;


    public QueueItem(Long contactId, ContactEvent event) {
        this.contactId = contactId;
        this.event = event;
        this.retryCount = 0;
    }

    /**
     *递增重试次数
     */
    public void incrementRetryCount() {
        this.retryCount++;
    }
}

