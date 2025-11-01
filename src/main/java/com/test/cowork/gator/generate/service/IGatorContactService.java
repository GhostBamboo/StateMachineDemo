package com.test.cowork.gator.generate.service;

import com.test.cowork.gator.generate.entity.GatorContactEntity;

import com.baomidou.mybatisplus.extension.service.IService;

public interface IGatorContactService extends IService<GatorContactEntity> {
    GatorContactEntity getByContactId(Long contactId);
    GatorContactEntity getById(Long id);
    void save(GatorContactEntity entity);
}
