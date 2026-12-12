package com.zhaizq.aio.new_common;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
public class BaseEntity {
    private Long createUid;
    private LocalDateTime createTime;
    private Long updateUid;
    private LocalDateTime updateTime;
}
