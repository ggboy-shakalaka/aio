package com.zhaizq.aio.message.entity;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@TableName("aio_message_user")
public class MessageUserEntity {
    private Long messageId;
    private Long userId;
    private Boolean isRead;

    public MessageUserEntity() {
    }

    public MessageUserEntity(Long messageId, Long userId) {
        this.messageId = messageId;
        this.userId = userId;
    }
}
