package zhaizq.aio.sso.mapper;

import org.apache.ibatis.annotations.Mapper;
import zhaizq.aio.new_common.BaseMapper;
import zhaizq.aio.sso.entity.SsoUserProjectLinkEntity;

@Mapper
public interface SsoUserProjectLinkMapper extends BaseMapper<SsoUserProjectLinkEntity> {
    default SsoUserProjectLinkEntity find(Long userId, Long projectId) {
        return lambdaQuery().eq(SsoUserProjectLinkEntity::getUserId, userId)
                .eq(SsoUserProjectLinkEntity::getProjectId, projectId).one();
    }
}
