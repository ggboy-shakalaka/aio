package zhaizq.aio.message;

import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zhaizq.aio.message.entity.MessageEntity;
import zhaizq.aio.message.entity.MessageTypeEnum;
import zhaizq.aio.message.entity.MessageUnreadEntity;
import zhaizq.aio.message.mapper.MessageMapper;
import zhaizq.aio.common.utils.SystemAssert;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageService {
    private final MessageMapper messageMapper;
    private final StringRedisTemplate redisTemplate;

    public Map<String, Integer> queryUserUnread(Long userId) {
        String redisKey = "USER_MESSAGE_UNREAD:" + userId;
        String redisStr = redisTemplate.boundValueOps(redisKey).get();

        Map<MessageTypeEnum, Integer> collect = JSON.parseObject(redisStr, new TypeReference<>(){});
        if (collect == null) {
            var list = messageMapper.selectUserUnread(userId);
            collect = list.stream().collect(Collectors.toMap(MessageUnreadEntity::getType, MessageUnreadEntity::getCount, (a, b) -> a));
            redisTemplate.boundValueOps(redisKey).set(JSON.toJSONString(collect), Duration.ofHours(1));
        }

        Map<MessageTypeEnum, Integer> finalMap = collect;
        return Arrays.stream(MessageTypeEnum.values()).collect(Collectors.toMap(Enum::name, v -> finalMap.getOrDefault(v, 0)));
    }

    @Transactional(rollbackFor = Exception.class)
    public void saveMessage(MessageEntity entity, Collection<Long> userIds) {
        SystemAssert.isNotNull(entity, "messageEntity can not be null");
        SystemAssert.isNotNull(entity.getType(), "messageEntity.type can not be null");
        SystemAssert.isNotNull(entity.getInfo(), "messageEntity.info can not be null");

        userIds = userIds.stream().filter(Objects::nonNull).distinct().sorted().toList();
        SystemAssert.isNotEmpty(userIds, "userIds can not be empty");

        entity.setCreateTime(LocalDateTime.now());

        messageMapper.insert(entity);
        messageMapper.insertMessageUsers(entity.getId(), userIds);
        updateMessageUnread(userIds, entity.getType(), 1);
    }

    @Transactional(rollbackFor = Exception.class)
    public void userRead(Long userId, Long messageId) {
        SystemAssert.isNotNull(userId, "userId can not be null");
        SystemAssert.isNotNull(messageId, "messageId can not be null");

        MessageEntity messageEntity = messageMapper.selectById(messageId);
        if (messageEntity != null) {
            int count = messageMapper.markMessageRead(messageId, userId);
            updateMessageUnread(List.of(userId), messageEntity.getType(), -count);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void userReadAll(Long userId, MessageTypeEnum messageType) {
        SystemAssert.isNotNull(userId, "userId can not be null");
        SystemAssert.isNotNull(messageType, "messageType can not be null");

        int count = messageMapper.markAllMessagesRead(userId);
        updateMessageUnread(List.of(userId), messageType, -count);
    }

    private void updateMessageUnread(Collection<Long> userIds, MessageTypeEnum type, int count) {
        if (userIds == null || userIds.isEmpty() || type == null || count == 0)
            return;

        userIds = userIds.stream().sorted().toList();
        messageMapper.incrementUnreadCounts(userIds, type, count);
        redisTemplate.delete(userIds.stream().map(id -> "USER_MESSAGE_UNREAD:" + id).toList());
    }
}
