package com.test.cowork.gator.generate.entity;

import lombok.Data;

@Data
public class GatorContactEntity {
    private Long contactId;
    private String name;
    private Long userId;
    private Long id;
    private Long updateTime;
    // 模拟的联系人实体类
    
    public Long getUserId() {
        return userId;
    }
    
    public Long getId() {
        return id;
    }
    
    public Long getUpdateTime() {
        return updateTime;
    }
}
