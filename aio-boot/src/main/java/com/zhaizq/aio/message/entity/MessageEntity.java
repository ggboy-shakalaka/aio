package com.zhaizq.aio.message.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import com.zhaizq.aio.new_common.BaseEntity;

@Getter
@Setter
@TableName("aio_message")
public class MessageEntity extends BaseEntity {
    private Long id;
    private MessageTypeEnum type;
    private Object info;
}
