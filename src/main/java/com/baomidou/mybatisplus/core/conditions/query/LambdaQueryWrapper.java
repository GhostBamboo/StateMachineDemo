package com.baomidou.mybatisplus.core.conditions.query;

import com.baomidou.mybatisplus.core.toolkit.support.SFunction;

public class LambdaQueryWrapper<T> extends QueryWrapper<T> {
    // 模拟 MybatisPlus LambdaQueryWrapper
    public <R> LambdaQueryWrapper<T> eq(SFunction<T, R> column, Object val) {
        return this;
    }
}
