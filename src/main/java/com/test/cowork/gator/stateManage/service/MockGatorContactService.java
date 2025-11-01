package com.test.cowork.gator.stateManage.service;

import com.test.cowork.gator.generate.entity.GatorContactEntity;
import com.test.cowork.gator.generate.service.IGatorContactService;
import org.springframework.stereotype.Service;

import java.util.concurrent.ConcurrentHashMap;

/**
 * 模拟 IGatorContactService
 * 仅用于测试，使用内存存储联系人
 */
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.service.IService;

@Service
public class MockGatorContactService implements IGatorContactService, IService<GatorContactEntity> {

    private final ConcurrentHashMap<Long, GatorContactEntity> store = new ConcurrentHashMap<>();

    @Override
    public GatorContactEntity getByContactId(Long contactId) {
        return store.get(contactId);
    }

    @Override
    public GatorContactEntity getById(Long id) {
        // 模拟实现，这里简单地假设 id 和 contactId 相同
        return store.get(id);
    }

    @Override
    public GatorContactEntity getOne(LambdaQueryWrapper<GatorContactEntity> queryWrapper) {
        // 模拟实现，直接返回第一个联系人
        return store.values().stream().findFirst().orElse(null);
    }

    @Override
    public void save(GatorContactEntity entity) {
        store.put(entity.getContactId(), entity);
    }
}
