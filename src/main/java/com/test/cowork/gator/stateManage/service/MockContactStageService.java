package com.test.cowork.gator.stateManage.service;

import com.test.cowork.gator.generate.entity.ContactStageEntity;
import com.test.cowork.gator.generate.service.IContactStageService;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟 IContactStageService
 * 仅用于测试，使用内存存储状态
 */
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;

@Service
public class MockContactStageService implements IContactStageService, IService<ContactStageEntity> {

    private final ConcurrentHashMap<Long, ContactStageEntity> store = new ConcurrentHashMap<>();

    @Override
    public ContactStageEntity getByContactId(Long contactId) {
        return store.get(contactId);
    }

    @Override
    public ContactStageEntity getOne(LambdaQueryWrapper<ContactStageEntity> queryWrapper) {
        // 模拟实现，直接返回第一个状态
        return store.values().stream().findFirst().orElse(null);
    }

    @Override
    public void save(ContactStageEntity entity) {
        store.put(entity.getContactId(), entity);
    }
}
