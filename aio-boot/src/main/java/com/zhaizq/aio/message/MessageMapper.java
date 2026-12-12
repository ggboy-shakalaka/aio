package com.zhaizq.aio.message;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import com.zhaizq.aio.new_common.BaseMapper;
import com.zhaizq.aio.message.entity.MessageEntity;
import com.zhaizq.aio.message.entity.MessageTypeEnum;
import com.zhaizq.aio.message.entity.MessageUnreadEntity;

import java.util.Collection;
import java.util.List;

@Mapper
public interface MessageMapper extends BaseMapper<MessageEntity> {
    List<MessageUnreadEntity> selectUserUnread(@Param("userId") Long userId);

    int insertMessageUsers(@Param("messageId") Long messageId, @Param("userIds") Collection<Long> userIds);

    int incrementUnreadCounts(@Param("userIds") Collection<Long> userIds, @Param("type") MessageTypeEnum type,
                              @Param("delta") int delta);

    int markMessageRead(@Param("messageId") Long messageId, @Param("userId") Long userId);

    int markAllMessagesRead(@Param("userId") Long userId);
}
