package zhaizq.aio.message.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import zhaizq.aio.message.entity.MessageTypeEnum;
import zhaizq.aio.message.entity.MessageEntity;
import zhaizq.aio.message.entity.MessageUnreadEntity;
import zhaizq.common.LambdaMapper;

import java.util.Collection;
import java.util.List;

@Mapper
public interface MessageMapper extends LambdaMapper<MessageEntity> {
    List<MessageUnreadEntity> selectUserUnread(@Param("userId") Long userId);

    int insertMessageUsers(@Param("messageId") Long messageId, @Param("userIds") Collection<Long> userIds);

    int incrementUnreadCounts(@Param("userIds") Collection<Long> userIds, @Param("type") MessageTypeEnum type,
                              @Param("delta") int delta);

    int markMessageRead(@Param("messageId") Long messageId, @Param("userId") Long userId);

    int markAllMessagesRead(@Param("userId") Long userId);
}
