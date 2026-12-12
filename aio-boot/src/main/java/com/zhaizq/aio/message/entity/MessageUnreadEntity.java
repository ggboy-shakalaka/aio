package com.zhaizq.aio.message.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("aio_message_unread")
public class MessageUnreadEntity {
    private Long userId;
    private MessageTypeEnum type;
    private Integer count;
}
