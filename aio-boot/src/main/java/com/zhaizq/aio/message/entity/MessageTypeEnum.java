package com.zhaizq.aio.message.entity;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum MessageTypeEnum {
    Normal("普通消息");

    private final String comment;
}