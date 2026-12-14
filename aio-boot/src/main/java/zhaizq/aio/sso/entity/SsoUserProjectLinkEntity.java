package zhaizq.aio.sso.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import zhaizq.aio.new_common.BaseEntity;

@Getter
@Setter
@TableName("sso_user_project_link")
public class SsoUserProjectLinkEntity extends BaseEntity {
    @TableId
    private Long id;
    private Long userId;
    private Long projectId;
    private Boolean enabled;
}
