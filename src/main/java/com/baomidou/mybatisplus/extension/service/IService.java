package com.baomidou.mybatisplus.extension.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;

public interface IService<T> {
    T getOne(LambdaQueryWrapper<T> queryWrapper);
}
