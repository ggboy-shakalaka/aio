package zhaizq.aio.sso.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Getter;
import lombok.Setter;
import zhaizq.aio.new_common.BaseEntity;

@Getter
@Setter
@TableName("sso_user")
public class SsoUserEntity extends BaseEntity {
    @TableId
    private Long id;
    private String username;
    private String password;
    private String nickname;
    private Boolean enabled;
}
