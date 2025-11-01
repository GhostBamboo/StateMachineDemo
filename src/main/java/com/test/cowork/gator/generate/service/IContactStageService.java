package com.test.cowork.gator.generate.service;

import com.test.cowork.gator.generate.entity.ContactStageEntity;

import com.baomidou.mybatisplus.extension.service.IService;

public interface IContactStageService extends IService<ContactStageEntity> {
    ContactStageEntity getByContactId(Long contactId);
    void save(ContactStageEntity entity);
}
