package zhaizq.aio.sso.entity;

import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.extension.handlers.Fastjson2TypeHandler;
import lombok.Getter;
import lombok.Setter;
import zhaizq.aio.new_common.BaseEntity;

import java.util.List;

@Getter
@Setter
@TableName(value = "sso_project", autoResultMap = true)
public class SsoProjectEntity extends BaseEntity {
    @TableId
    private Long id;
    private String name;
    private String appKey;
    private String appSecret;
    @TableField(typeHandler = Fastjson2TypeHandler.class)
    private List<String> redirectUris;
    private Boolean enabled;
    private Boolean defaultAllowLogin;
}
