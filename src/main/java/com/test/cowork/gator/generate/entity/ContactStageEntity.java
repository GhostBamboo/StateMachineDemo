package com.test.cowork.gator.generate.entity;

import lombok.Data;

@Data
public class ContactStageEntity {
    private Long contactId;
    private String currentStage;
    // 模拟的持久化实体类，仅包含状态信息
}
